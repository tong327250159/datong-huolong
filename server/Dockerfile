# ---------- 构建 ----------
FROM node:20-slim AS build
WORKDIR /app

COPY package.json ./
# 国内服务器从 GitHub Releases 下 better-sqlite3 预编译包会超时，走 npmmirror 二进制镜像；海外服务器可删掉这行
ENV npm_config_better_sqlite3_binary_host=https://registry.npmmirror.com/-/binary/better-sqlite3
RUN npm install --no-audit --no-fund

COPY tsconfig.json ./
COPY src ./src
RUN npm run build

# ---------- 生产依赖 ----------
FROM node:20-slim AS prod-deps
WORKDIR /app
COPY package.json ./
# 国内服务器从 GitHub Releases 下 better-sqlite3 预编译包会超时，走 npmmirror 二进制镜像；海外服务器可删掉这行
ENV npm_config_better_sqlite3_binary_host=https://registry.npmmirror.com/-/binary/better-sqlite3
RUN npm install --omit=dev --no-audit --no-fund && npm cache clean --force

# ---------- 运行 ----------
FROM node:20-slim
ENV NODE_ENV=production \
    PORT=8080 \
    HOST=0.0.0.0 \
    DB_PATH=/app/data/huolong.db

WORKDIR /app

RUN apt-get update \
 && apt-get install -y --no-install-recommends dumb-init \
 && rm -rf /var/lib/apt/lists/*

COPY --from=prod-deps /app/node_modules ./node_modules
COPY --from=build /app/dist ./dist
COPY config ./config
COPY package.json ./
# 国内服务器从 GitHub Releases 下 better-sqlite3 预编译包会超时，走 npmmirror 二进制镜像；海外服务器可删掉这行
ENV npm_config_better_sqlite3_binary_host=https://registry.npmmirror.com/-/binary/better-sqlite3

RUN mkdir -p /app/data && chown -R node:node /app
USER node

EXPOSE 8080 8443

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD ["node", "dist/healthcheck.js"]

ENTRYPOINT ["dumb-init", "--"]
CMD ["node", "dist/index.js"]