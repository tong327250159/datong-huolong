#!/usr/bin/env bash
# ============================================================================
# 生成 wss 用自签证书（ECDSA P-256）+ 证书指纹 pin.txt
#
# 用法（仓库根目录执行）：
#   ./scripts/gen-cert.sh --out server/certs --san IP:1.2.3.4,IP:127.0.0.1,DNS:localhost
#
# 参数：
#   --out DIR     证书输出目录，默认 server/certs（产出 server.crt / server.key / pin.txt）
#   --san LIST    逗号分隔的 SAN，默认 IP:127.0.0.1,IP:10.0.2.2,DNS:localhost
#                 公网服务器必须把公网 IP 写进 SAN：--san IP:<公网IP>,IP:127.0.0.1,DNS:localhost
#   --days N      有效期天数，默认 3650
#   --cn NAME     证书 CN，默认 datong-huolong
#   --force, -f   目录里已有证书时覆盖（换证书后所有玩家都要重新填新指纹！）
#
# 依赖 openssl（1.1.1+，云服务器自带）。没有 openssl 的环境用 Node 等价工具：
#   node server/dist/tools/selfcert.js --out server/certs --san IP:1.2.3.4,IP:127.0.0.1,DNS:localhost --days 3650
# 两者产物口径一致：pin = base64(sha256(SubjectPublicKeyInfo DER))，与 Android 端 CertPin.kt 一致。
# ============================================================================
set -euo pipefail

OUT="server/certs"
SANS="IP:127.0.0.1,IP:10.0.2.2,DNS:localhost"
DAYS=3650
CN="datong-huolong"
FORCE=0

usage() {
  sed -n '2,18p' "$0" | sed 's/^# \{0,1\}//'
}

while [ $# -gt 0 ]; do
  case "$1" in
    --out|-o) OUT="${2:?--out 需要目录}"; shift 2 ;;
    --san)    SANS="${2:?--san 需要逗号分隔的 SAN 列表}"; shift 2 ;;
    --days)   DAYS="${2:?--days 需要天数}"; shift 2 ;;
    --cn)     CN="${2:?--cn 需要名字}"; shift 2 ;;
    --force|-f) FORCE=1; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "未知参数：$1（--help 看用法）" >&2; exit 2 ;;
  esac
done

if ! command -v openssl >/dev/null 2>&1; then
  echo "找不到 openssl。改用 Node 等价工具：" >&2
  echo "  node server/dist/tools/selfcert.js --out \"$OUT\" --san \"$SANS\" --days \"$DAYS\" --cn \"$CN\"" >&2
  exit 1
fi

CERT="$OUT/server.crt"
KEY="$OUT/server.key"
PIN="$OUT/pin.txt"

if [ -e "$CERT" ] || [ -e "$KEY" ]; then
  if [ "$FORCE" != "1" ]; then
    echo "目录 $OUT 里已有证书（要覆盖请加 --force；换证书后所有客户端都要改填新指纹）" >&2
    exit 1
  fi
fi

umask 077
mkdir -p "$OUT"

openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes \
  -keyout "$KEY" -out "$CERT" -days "$DAYS" -subj "/CN=$CN" \
  -addext "subjectAltName=$SANS" \
  -addext "basicConstraints=critical,CA:FALSE" \
  -addext "keyUsage=critical,digitalSignature" \
  -addext "extendedKeyUsage=serverAuth" >/dev/null 2>&1

chmod 600 "$KEY"
chmod 644 "$CERT"

# pin = base64(sha256(SPKI DER))，前面带 "sha256/"（OkHttp CertificatePinner 格式）
PIN_B64="$(openssl x509 -in "$CERT" -pubkey -noout \
  | openssl pkey -pubin -outform der \
  | openssl dgst -sha256 -binary \
  | openssl base64 -A)"
printf 'sha256/%s\n' "$PIN_B64" > "$PIN"
chmod 644 "$PIN"

echo "证书  : $CERT"
echo "私钥  : $KEY（勿外传，已设 600）"
echo "SAN   : $SANS"
echo "有效期: $DAYS 天"
echo "指纹  : sha256/$PIN_B64"
echo "指纹已写入 $PIN —— App 连接页「证书指纹」栏填这一串。"