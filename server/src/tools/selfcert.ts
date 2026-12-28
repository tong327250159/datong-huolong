/**
 * 纯 Node 自签证书生成器（无 openssl 依赖）。
 *
 * 用途：
 * - Linux 服务器上优先用 scripts/gen-cert.sh（openssl）；本工具是没有 openssl 的环境
 *   （如 Windows 本机演练、单元测试）的等价替代，产物格式完全一致：
 *   ECDSA P-256 自签证书 + PKCS#8 私钥 PEM，SAN 带 IP/DNS，指纹 = sha256(SPKI DER) 的 base64
 *   （与 OkHttp CertificatePinner 的 "sha256/<base64>" 口径一致）。
 *
 * 用法：
 *   node dist/tools/selfcert.js --out certs --san IP:127.0.0.1,IP:10.0.2.2,DNS:localhost --days 3650
 */
import { createHash, generateKeyPairSync, randomBytes, sign } from 'node:crypto';
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

export interface SelfSignedOptions {
  commonName?: string;
  /** SAN 列表，例如 ['IP:1.2.3.4', 'IP:127.0.0.1', 'DNS:localhost']（只支持 IPv4） */
  sans?: string[];
  days?: number;
}

export interface SelfSignedCert {
  certPem: string;
  keyPem: string;
  /** OkHttp CertificatePinner 口径的 SHA-256 SPKI 指纹（base64，不含 "sha256/" 前缀） */
  pinSha256: string;
}

// ------------------------------------------------------------------ 最小 ASN.1 DER 编码

function derLength(length: number): Buffer {
  if (length < 0x80) return Buffer.from([length]);
  const bytes: number[] = [];
  let v = length;
  while (v > 0) {
    bytes.unshift(v & 0xff);
    v = Math.floor(v / 256);
  }
  return Buffer.from([0x80 | bytes.length, ...bytes]);
}

function tlv(tag: number, ...parts: Buffer[]): Buffer {
  const body = Buffer.concat(parts);
  return Buffer.concat([Buffer.from([tag]), derLength(body.length), body]);
}

function seq(...parts: Buffer[]): Buffer {
  return tlv(0x30, ...parts);
}

function set(...parts: Buffer[]): Buffer {
  return tlv(0x31, ...parts);
}

/** 正整数（自动补前导 0 防最高位为 1 被当负数） */
function int(value: number | Buffer): Buffer {
  let bytes: Buffer;
  if (typeof value === 'number') {
    const arr: number[] = [];
    let v = value;
    if (v === 0) arr.push(0);
    while (v > 0) {
      arr.unshift(v & 0xff);
      v = Math.floor(v / 256);
    }
    bytes = Buffer.from(arr);
  } else {
    bytes = value;
  }
  if (bytes.length === 0) bytes = Buffer.from([0]);
  if ((bytes[0] & 0x80) !== 0) bytes = Buffer.concat([Buffer.from([0]), bytes]);
  return tlv(0x02, bytes);
}

function oid(dotted: string): Buffer {
  const parts = dotted.split('.').map((p) => Number.parseInt(p, 10));
  const bytes: number[] = [parts[0] * 40 + parts[1]];
  for (const part of parts.slice(2)) {
    if (part < 128) {
      bytes.push(part);
      continue;
    }
    const chunk: number[] = [];
    let v = part;
    while (v > 0) {
      chunk.unshift(v & 0x7f);
      v = Math.floor(v / 128);
    }
    for (let i = 0; i < chunk.length - 1; i += 1) chunk[i] |= 0x80;
    bytes.push(...chunk);
  }
  return tlv(0x06, Buffer.from(bytes));
}

function utcOrGeneralTime(date: Date): Buffer {
  const pad = (n: number, width = 2): string => String(n).padStart(width, '0');
  const body =
    pad(date.getUTCMonth() + 1) +
    pad(date.getUTCDate()) +
    pad(date.getUTCHours()) +
    pad(date.getUTCMinutes()) +
    pad(date.getUTCSeconds()) +
    'Z';
  const year = date.getUTCFullYear();
  if (year >= 1950 && year <= 2049) return tlv(0x17, Buffer.from(pad(year % 100) + body, 'ascii'));
  return tlv(0x18, Buffer.from(pad(year, 4) + body, 'ascii'));
}

function name(cn: string): Buffer {
  return seq(set(seq(oid('2.5.4.3'), tlv(0x0c, Buffer.from(cn, 'utf8')))));
}

function extension(extnId: string, critical: boolean, value: Buffer): Buffer {
  const parts: Buffer[] = [oid(extnId)];
  if (critical) parts.push(tlv(0x01, Buffer.from([0xff])));
  parts.push(tlv(0x04, value));
  return seq(...parts);
}

function subjectAltName(sans: string[]): Buffer {
  const names: Buffer[] = [];
  for (const raw of sans) {
    const entry = raw.trim();
    if (entry === '') continue;
    const idx = entry.indexOf(':');
    if (idx <= 0) throw new Error(`SAN 格式不对：${entry}（应形如 IP:1.2.3.4 或 DNS:localhost）`);
    const kind = entry.slice(0, idx).trim().toUpperCase();
    const value = entry.slice(idx + 1).trim();
    if (kind === 'IP') {
      const pieces = value.split('.');
      const octets = pieces.map((x) => Number.parseInt(x, 10));
      if (
        pieces.length !== 4 ||
        octets.some((n, i) => !Number.isInteger(n) || n < 0 || n > 255 || String(n) !== pieces[i])
      ) {
        throw new Error(`SAN IP 只支持 IPv4：${entry}`);
      }
      names.push(tlv(0x87, Buffer.from(octets)));
    } else if (kind === 'DNS') {
      if (value === '') throw new Error(`SAN DNS 不能为空：${entry}`);
      names.push(tlv(0x82, Buffer.from(value, 'ascii')));
    } else {
      throw new Error(`不支持的 SAN 类型：${entry}（支持 IP:x.x.x.x / DNS:name）`);
    }
  }
  if (names.length === 0) throw new Error('SAN 不能为空');
  return seq(...names);
}

function toPem(label: string, der: Buffer): string {
  const lines = der.toString('base64').match(/.{1,64}/g) ?? [];
  return `-----BEGIN ${label}-----\n${lines.join('\n')}\n-----END ${label}-----\n`;
}

// ------------------------------------------------------------------ 对外

export function generateSelfSignedCert(options: SelfSignedOptions = {}): SelfSignedCert {
  const commonName = options.commonName ?? 'datong-huolong';
  const days = options.days ?? 3650;
  const sans = options.sans ?? ['IP:127.0.0.1', 'DNS:localhost'];
  if (!Number.isFinite(days) || days < 1 || days > 36500) throw new Error(`有效期天数不合法：${days}`);

  const { publicKey, privateKey } = generateKeyPairSync('ec', {
    namedCurve: 'prime256v1',
    publicKeyEncoding: { type: 'spki', format: 'der' },
    privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  });
  const spki = publicKey as Buffer;

  // AlgorithmIdentifier: ecdsa-with-SHA256（OID 1.2.840.10045.4.3.2，无参数）
  const sigAlg = seq(oid('1.2.840.10045.4.3.2'));

  const serial = randomBytes(8);
  serial[0] &= 0x7f;
  if (serial[0] === 0) serial[0] = 1;

  const now = Date.now();
  // notBefore 往前挪 1 天，容忍客户端/服务器之间的少量时钟偏差
  const notBefore = new Date(now - 24 * 60 * 60 * 1000);
  const notAfter = new Date(now + days * 24 * 60 * 60 * 1000);

  const tbs = seq(
    tlv(0xa0, int(2)), // version v3
    int(serial),
    sigAlg,
    name(commonName), // issuer
    seq(utcOrGeneralTime(notBefore), utcOrGeneralTime(notAfter)), // validity
    name(commonName), // subject（自签：issuer = subject）
    spki, // subjectPublicKeyInfo
    tlv(
      0xa3, // extensions [3] EXPLICIT
      seq(
        extension('2.5.29.19', true, seq()), // basicConstraints: CA:FALSE
        extension('2.5.29.15', true, tlv(0x03, Buffer.from([0x07, 0x80]))), // keyUsage: digitalSignature
        extension('2.5.29.37', false, seq(oid('1.3.6.1.5.5.7.3.1'))), // extKeyUsage: serverAuth
        extension('2.5.29.17', false, subjectAltName(sans)), // subjectAltName
      ),
    ),
  );

  const signature = sign('sha256', tbs, { key: privateKey, dsaEncoding: 'der' });
  const certDer = seq(tbs, sigAlg, tlv(0x03, Buffer.concat([Buffer.from([0x00]), signature])));
  const pinSha256 = createHash('sha256').update(spki).digest('base64');

  return { certPem: toPem('CERTIFICATE', certDer), keyPem: privateKey, pinSha256 };
}

// ------------------------------------------------------------------ CLI

interface CliOptions {
  out: string;
  sans: string[];
  days: number;
  cn: string;
}

function parseCli(argv: string[]): CliOptions {
  const opts: CliOptions = { out: 'certs', sans: ['IP:127.0.0.1', 'DNS:localhost'], days: 3650, cn: 'datong-huolong' };
  for (let i = 0; i < argv.length; i += 1) {
    const flag = argv[i];
    const next = (): string => {
      const value = argv[i + 1];
      if (value === undefined) throw new Error(`参数 ${flag} 缺少取值`);
      i += 1;
      return value;
    };
    if (flag === '--out' || flag === '-o') opts.out = next();
    else if (flag === '--san') opts.sans = next().split(',').map((s) => s.trim()).filter((s) => s !== '');
    else if (flag === '--days') opts.days = Number.parseInt(next(), 10);
    else if (flag === '--cn') opts.cn = next();
    else if (flag === '--help' || flag === '-h') {
      console.log('用法: node dist/tools/selfcert.js --out certs --san IP:1.2.3.4,IP:127.0.0.1,DNS:localhost --days 3650 --cn datong-huolong');
      process.exit(0);
    } else {
      throw new Error(`未知参数：${flag}`);
    }
  }
  return opts;
}

function main(): void {
  const opts = parseCli(process.argv.slice(2));
  const { certPem, keyPem, pinSha256 } = generateSelfSignedCert({
    commonName: opts.cn,
    sans: opts.sans,
    days: opts.days,
  });
  mkdirSync(opts.out, { recursive: true, mode: 0o700 });
  const certFile = join(opts.out, 'server.crt');
  const keyFile = join(opts.out, 'server.key');
  const pinFile = join(opts.out, 'pin.txt');
  writeFileSync(certFile, certPem, { mode: 0o644 });
  writeFileSync(keyFile, keyPem, { mode: 0o600 });
  writeFileSync(pinFile, `sha256/${pinSha256}\n`);
  console.log(
    JSON.stringify(
      { ok: true, certFile, keyFile, pinFile, pin: `sha256/${pinSha256}`, san: opts.sans, days: opts.days },
      null,
      2,
    ),
  );
  console.log(`\n证书指纹（填到 App 的「证书指纹」栏）：sha256/${pinSha256}`);
}

if (require.main === module) {
  try {
    main();
  } catch (error) {
    console.error('[selfcert] 失败：', error instanceof Error ? error.message : String(error));
    process.exit(1);
  }
}