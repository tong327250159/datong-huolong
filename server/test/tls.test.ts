import { describe, expect, it } from 'vitest';
import { createHash, X509Certificate } from 'node:crypto';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { get as httpsGet } from 'node:https';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { WebSocket } from 'ws';
import { loadConfig } from '../src/config';
import { Db } from '../src/db/sqlite';
import { silentLogger } from '../src/log/logger';
import { createRuntime, startServer, type ServerHandle } from '../src/ws/server';
import { generateSelfSignedCert } from '../src/tools/selfcert';

const TMP_ROOT = mkdtempSync(join(tmpdir(), 'huolong-tls-test-'));

function writeCertPair(name: string, sans: string[]): { certFile: string; keyFile: string; certPem: string; pin: string } {
  const generated = generateSelfSignedCert({ sans, days: 30 });
  const dir = join(TMP_ROOT, name);
  const certFile = join(dir, 'server.crt');
  const keyFile = join(dir, 'server.key');
  mkdirSync(dir, { recursive: true });
  writeFileSync(certFile, generated.certPem);
  writeFileSync(keyFile, generated.keyPem);
  return { certFile, keyFile, certPem: generated.certPem, pin: generated.pinSha256 };
}

function openAndHello(url: string, options: { ca?: string } = {}): Promise<{ ok: boolean; error?: string; helloOk?: unknown }> {
  return new Promise((resolve) => {
    const ws = new WebSocket(url, { ca: options.ca, handshakeTimeout: 4000 });
    let settled = false;
    const finish = (value: { ok: boolean; error?: string; helloOk?: unknown }): void => {
      if (settled) return;
      settled = true;
      try {
        ws.close();
      } catch {
        /* ignore */
      }
      resolve(value);
    };
    ws.once('open', () => {
      ws.send(
        JSON.stringify({
          v: 1,
          type: 'hello',
          seq: 1,
          ts: Date.now(),
          data: { protocolVersion: 1, clientVersion: 'vitest-tls' },
        }),
      );
    });
    ws.on('message', (raw) => {
      const frame = JSON.parse(raw.toString()) as { type: string; data: unknown };
      if (frame.type === 'hello.ok') finish({ ok: true, helloOk: frame.data });
    });
    ws.once('error', (error: Error) => finish({ ok: false, error: error.message }));
    ws.once('close', (code) => finish({ ok: false, error: `closed ${code}` }));
  });
}

function getHealthz(port: number): Promise<{ status: number; body: string }> {
  return new Promise((resolve, reject) => {
    const req = httpsGet(
      { host: '127.0.0.1', port, path: '/healthz', rejectUnauthorized: false, timeout: 4000 },
      (res) => {
        let body = '';
        res.setEncoding('utf8');
        res.on('data', (chunk) => (body += chunk));
        res.on('end', () => resolve({ status: res.statusCode ?? 0, body }));
      },
    );
    req.on('timeout', () => req.destroy(new Error('healthz timeout')));
    req.on('error', reject);
  });
}

describe('自签证书生成器（纯 Node）', () => {
  it('生成的证书可被 X509Certificate 解析：SAN 含 IP/DNS、自签校验通过、指纹 = sha256(SPKI) base64', () => {
    const generated = generateSelfSignedCert({
      commonName: 'datong-huolong',
      sans: ['IP:127.0.0.1', 'IP:10.0.2.2', 'DNS:localhost'],
      days: 3650,
    });
    const cert = new X509Certificate(generated.certPem);
    expect(cert.subject).toContain('CN=datong-huolong');
    expect(cert.issuer).toBe(cert.subject);
    expect(cert.subjectAltName).toContain('IP Address:127.0.0.1');
    expect(cert.subjectAltName).toContain('IP Address:10.0.2.2');
    expect(cert.subjectAltName).toContain('DNS:localhost');
    expect(cert.verify(cert.publicKey)).toBe(true);
    expect(cert.ca).toBe(false);
    const spki = cert.publicKey.export({ type: 'spki', format: 'der' });
    const pin = createHash('sha256').update(spki).digest('base64');
    expect(generated.pinSha256).toBe(pin);
    expect(generated.keyPem).toContain('-----BEGIN PRIVATE KEY-----');
  });

  it('SAN 写错（非 IPv4）直接报错，不会生成一张连不上的证书', () => {
    expect(() => generateSelfSignedCert({ sans: ['IP:300.1.1.1'] })).toThrow(/IPv4/);
    expect(() => generateSelfSignedCert({ sans: ['URL:http://x'] })).toThrow(/不支持/);
  });
});

describe('TLS 配置读取', () => {
  it('TLS_CERT_FILE / TLS_KEY_FILE 都不设 -> 明文（内网调试）', () => {
    expect(loadConfig({} as NodeJS.ProcessEnv).tls).toBeNull();
  });

  it('只设其中一个 -> 启动前就报错', () => {
    expect(() =>
      loadConfig({ TLS_CERT_FILE: '/certs/server.crt' } as unknown as NodeJS.ProcessEnv),
    ).toThrow(/TLS 配置不完整/);
    expect(() =>
      loadConfig({ TLS_KEY_FILE: '/certs/server.key' } as unknown as NodeJS.ProcessEnv),
    ).toThrow(/TLS 配置不完整/);
  });

  it('两个都设 -> tls 配置生效', () => {
    const config = loadConfig({
      PORT: '8443',
      TLS_CERT_FILE: '/certs/server.crt',
      TLS_KEY_FILE: '/certs/server.key',
    } as unknown as NodeJS.ProcessEnv);
    expect(config.port).toBe(8443);
    expect(config.tls).toEqual({ certFile: '/certs/server.crt', keyFile: '/certs/server.key' });
  });
});

describe('wss 单端口服务端', () => {
  async function bootTls(pair: { certFile: string; keyFile: string }): Promise<{ handle: ServerHandle; db: Db; port: number }> {
    const config = loadConfig({
      HOST: '127.0.0.1',
      PORT: '0',
      DB_PATH: ':memory:',
      TLS_CERT_FILE: pair.certFile,
      TLS_KEY_FILE: pair.keyFile,
    } as unknown as NodeJS.ProcessEnv);
    const db = new Db(':memory:');
    const runtime = createRuntime(config, silentLogger(), db);
    const handle = await startServer(runtime);
    return { handle, db, port: handle.port };
  }

  it('https 同端口：健康检查返回 tls:true；受信任客户端 wss 握手后 hello -> hello.ok', async () => {
    const a = writeCertPair('a', ['IP:127.0.0.1']);
    const { handle, db, port } = await bootTls(a);
    try {
      expect(port).toBeGreaterThan(0);
      const health = await getHealthz(port);
      expect(health.status).toBe(200);
      expect(JSON.parse(health.body)).toMatchObject({ ok: true, tls: true, rooms: 10, publicRooms: 10 });

      const good = await openAndHello(`wss://127.0.0.1:${port}`, { ca: a.certPem });
      expect(good.ok).toBe(true);
      expect(good.helloOk).toMatchObject({ protocolVersion: 1 });
    } finally {
      await handle.close();
      db.close();
    }
  });

  it('证书不被信任（默认系统 CA）连不上；换了一张证书（B 的 CA 去连 A）也连不上', async () => {
    const a = writeCertPair('a2', ['IP:127.0.0.1']);
    const b = writeCertPair('b2', ['IP:127.0.0.1']);
    const { handle, db, port } = await bootTls(a);
    try {
      const untrusted = await openAndHello(`wss://127.0.0.1:${port}`);
      expect(untrusted.ok).toBe(false);
      expect(String(untrusted.error)).toMatch(/self.signed|self signed|unable to verify/i);

      // 用 B 的证书当 CA 去连 A：握手阶段就失败（换证书 = 直接拒绝）
      const swapped = await openAndHello(`wss://127.0.0.1:${port}`, { ca: b.certPem });
      expect(swapped.ok).toBe(false);
      expect(String(swapped.error)).toMatch(/unable to verify|self.signed|self signed/i);
    } finally {
      await handle.close();
      db.close();
    }
  });

  it('证书与私钥不匹配时 startServer 明确报错', async () => {
    const a = writeCertPair('a3', ['IP:127.0.0.1']);
    const b = writeCertPair('b3', ['IP:127.0.0.1']);
    const config = loadConfig({
      HOST: '127.0.0.1',
      PORT: '0',
      DB_PATH: ':memory:',
      TLS_CERT_FILE: a.certFile,
      TLS_KEY_FILE: b.keyFile,
    } as unknown as NodeJS.ProcessEnv);
    const db = new Db(':memory:');
    const runtime = createRuntime(config, silentLogger(), db);
    await expect(startServer(runtime)).rejects.toThrow(/TLS 证书\/私钥加载失败/);
    db.close();
  });
});

process.on('exit', () => {
  try {
    rmSync(TMP_ROOT, { recursive: true, force: true });
  } catch {
    /* ignore */
  }
});