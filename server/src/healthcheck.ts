/**
 * 容器 HEALTHCHECK 用：请求本机 /healthz，200 退出 0，否则退出 1。
 * 自动按环境变量判断 http 还是 https（TLS_CERT_FILE + TLS_KEY_FILE 同时存在即 https）。
 */
import http from 'node:http';
import https from 'node:https';

function main(): void {
  const parsedPort = Number.parseInt(process.env.PORT ?? '8080', 10);
  const port = Number.isFinite(parsedPort) && parsedPort > 0 ? parsedPort : 8080;
  const tls = (process.env.TLS_CERT_FILE ?? '').trim() !== '' && (process.env.TLS_KEY_FILE ?? '').trim() !== '';

  const done = (ok: boolean): void => {
    process.exit(ok ? 0 : 1);
  };

  const req = tls
    ? https.get(
        { host: '127.0.0.1', port, path: '/healthz', timeout: 4000, rejectUnauthorized: false },
        (res) => {
          res.resume();
          done(res.statusCode === 200);
        },
      )
    : http.get({ host: '127.0.0.1', port, path: '/healthz', timeout: 4000 }, (res) => {
        res.resume();
        done(res.statusCode === 200);
      });
  req.on('timeout', () => {
    req.destroy();
    done(false);
  });
  req.on('error', () => done(false));
}

main();