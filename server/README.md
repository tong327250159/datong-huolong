# 大同攉龙 · 服务端（阶段 6：wss/TLS · 内置机器人 · 备份 · 部署就绪，v0.12.1）

Node.js + TypeScript + ws + SQLite，单进程、单端口、Docker Compose 一键部署。
房间层负责连接与权限，`game/` 是一套无 IO 的纯函数引擎，`session.ts` 把两者接起来：
**发牌 → 亮主 → 埋底 → 扣王 → 39 墩出牌 → 结算 → 下一局**，全程服务端权威判定，客户端只发意图。

阶段 6 新增：同端口 `https + wss`（自签证书 + App 公钥指纹固定）、自签证书工具 `tools/selfcert.js`、
在线热备/校验工具 `tools/db-backup.js`、容器健康检查 `dist/healthcheck.js`；部署与迁移见 **`../docs/deploy.md`**，
实测记录见 **`../docs/05-迁移演练记录.md`**。
0.6.1 新增 **内置机器人补位**：上行 `room.fillBots`（房主在等待页一键补满空位成 `机器人1/2/3`，`isBot=true`），
机器人自动准备、自动亮主（无人亮主 4 秒后由持王托管座位亮 1 张，真人有王时不抢）、自动埋底、800ms 自动跳过扣王、1.5 秒自动出牌；
`room.kick` 可移出机器人换真人；无在线真人时停止自动开下一局。协议见 `../docs/01-通信协议-v1.md`，实测见 `../docs/screens/bots-e2e/report.json`。


> **0.12.1（2026-12-20）修复打 3 在线玩家未点全扣仍被超时代扣并开局**（`rules.config.json` configVersion 1.6.1，对应 Android 0.20.1）：`session.ts` 新增 `onKouwangTimeout`——速升打 3 扣王窗口到点时，若仍有在线、非托管、未表态且手里有大王的玩家，**不代扣、不关窗、不进入 PLAYING**，只顺延窗口 15 秒并广播 `game.zhaixingWindow {extended:true, waitingSeats, hint}`；`closeKouwang` 关窗前再次校验，只有托管/离线（`isAutoPlay=true`）的持王座位才由服务端代扣全部大王；`hurryIfAuto` 在 KOUWANG 阶段收到主动托管时立即代扣该座全部大王；`beginKouwang` 提示改为「必须点全扣才能开始，超时不会代扣」；`config/rules.config.json` 升 1.6.1 同步 `forceAllBigJokersNote`，`package.json`/`package-lock.json` 升 0.12.1、镜像 tag 0.12.1；`npm run typecheck` 通过、`npm test` **132/132**（6 文件，退出码 0；新增在线 3 大王连过 3 个窗口仍停 KOUWANG + 主动托管代扣 2 条，并修 room 测试收尾定时器泄漏）、`npm run build` 成功，已部署 `datong-huolong-server:0.12.1`（健康检查正常，容器内配置 1.6.1，既有房间恢复）。
> **0.12.0（2026-12-20）速升规则修订 + 房主自选玩法**（`rules.config.json` configVersion 1.6.0，对应 Android 0.20.0）：① **房主可选两套玩法**：`RuleMode = 'standard' | 'fast'`，`withRuleMode(rules, mode)` 在 `standard` 时关闭全部速升规则、`fast` 时启用；房间新增 `ruleMode`（默认 `fast`，旧快照缺省按 `fast` 兼容），上行帧 `room.ruleMode {mode:"standard"|"fast"}` 仅房主可在 `WAITING`/`FINISHED` 切换，开局后拒绝；`room.state` 广播 `ruleMode`；② **打 3 三王入底 3→J**：速升规则打 3 时三王仍强制全部入底（埋底最多 3 分牌、持王者须全扣、超时代扣、机器人自动全扣）；结算时若赢方应升级且底牌 3 王，不再按摘星 +9 到 Q，改为直接升到 J（若当前级别低于 J：升幅=J−当前，3→J 为 8 级、积分 ±80，`upgradeReason="fast"`，`upgrade.promotion.trigger="level3-jokers"`）；赢方已达 J 或以上或闲家 <120 被抠底时按原口径；③ **回退须闲家 ≥120**：打 J/A 被闲家级牌（最后一手含当前级牌）抠底且闲家最终 ≥120 才回退（J→3、A→J，庄家同座继续坐庄、双方不升级、积分不变）；闲家 <120 不触发（打 J 庄家方不升级，打 A 庄家方过 A 即 `matchOver=true`）；④ **打 J/A 底牌 3 王抠底直达 J**：`laodi && xianWin && jokers>=3 && roundLevel ∈ {J,A}` 时闲家方直接升到 J（升幅=J−当前，积分按实际升幅 ×10，`upgrade.promotion.trigger="triple-joker-laodi"`），并换闲家坐庄，优先于打 J/A 回退；若闲家已达 J 或以上则不回退、按摘星 +9 正常升级（封顶 A，原为 A 时按 `wasAtAce` 判整场结束）。`src/game/rules.ts / settle.ts / session.ts / rooms/room.ts / ws/handlers.ts` 与配置、`package.json`/`package-lock.json`（0.12.0）、`docker-compose.yml`（镜像 0.12.0）同步更新；`docs/rules.config.json` 升 1.6.0、`docs/00-规则冻结-v1.md` 升 v1.6。服务端 `npm run typecheck` 通过、`npm test` **130/130**（6 文件，新增 8 条覆盖打 3 直达/未过线/原规则、J/A 三王直达及优先级、J 三王 <120、闲家已 ≥J、J ≥120 回退、A <120 庄家过 A 与 room 切换权限），`npm run build` 成功，已部署镜像 `datong-huolong-server:0.12.0`（健康检查 `ok:true, tls:true`，容器内配置 1.6.0）。
> **0.11.0（2026-12-20）速升规则**（`rules.config.json` configVersion 1.5.0，对应 Android 0.19.0）：新增 `fastLevel` 规则块——① **打 3 必扣 3 个大王**：当前级牌为 3 时，庄家埋底最多埋 3 张分牌（`validateBury/chooseAutoBury` 的 `maxPointCards`），持大王者必须一次提交手里全部大王、不能跳过、超时由服务端代扣，机器人/托管自动全扣，无大王者跳过；3 王入底按摘星 +9 级，从 3 直接升到 Q；② **打 J 闲家用 J 抠底成功** → 庄家继续坐庄、庄家方级别回 3；**打 A 闲家用 A 抠底成功** → 庄家继续坐庄、级别回 J（不结束整场、不算打过 A）；回退局双方不升级、积分不变、`upgradeReason='rollback'`、`matchOver=false`，与闲家是否过 120 分无关；最后一手不含当前级牌仍按原规则结算。服务端测试 122/122 通过，已部署镜像 `datong-huolong-server:0.11.0`（健康检查 `ok:true, tls:true`）。
---

## 1. 已完成能力

| 目标 | 状态 |
|---|---|
| 6 位房间码 + 房间密码 + session token 三级校验 | ✅ |
| 房主建房、踢人、解散；4 人 4 座，人齐且全准备才能开局 | ✅ |
| 断线重连（token 恢复原座位 + 补手牌 + 补当前墩） | ✅ |
| 单端口（HTTP 仅 `/healthz`，其余 426 升级为 WebSocket） | ✅ |
| 内置机器人补位（`room.fillBots`，自动亮主/埋底/跳过扣王/出牌；可 `room.kick` 移出） | ✅ 0.6.1（room 5 + session 2 单测，公网模拟器整局实测） |
| 限流：单 IP 连接数、单连接帧率、建房/进房频率、密码爆破锁定 | ✅ |
| 日志脱敏：token / 密码 / 手牌 / 牌 id 一律打码 | ✅ |
| 规则引擎：发牌、亮主定主、埋底、扣王、跟牌、比大小、计分、升级 | ✅ 37 单测 |
| 对局流程：五阶段状态机 + 按玩家裁剪广播 + 两种超时 + 连局 | ✅ 18 单测 |
| 手牌只走单播，服务端不落盘手牌 | ✅ |
| **wss/TLS（阶段 6）**：`TLS_CERT_FILE`+`TLS_KEY_FILE` 同端口 https+wss；只开 TLS 不开明文；`/healthz` 带 `tls` 字段 | ✅ 8 单测 + 本机/模拟器实测 |
| **自签证书工具** `dist/tools/selfcert.js`：ECDSA P-256，SAN 可配，同时输出 `server.crt/server.key/pin.txt`（pin = base64(sha256(SPKI))） | ✅ tls.test.ts 覆盖 + 演练实跑 |
| **备份工具** `dist/tools/db-backup.js backup|verify`：Online Backup API 热备 + `integrity_check` + 行数统计 | ✅ 2 单测 + 演练/实测实跑 |
| **容器健康检查** `dist/healthcheck.js`（compose healthcheck 用，不依赖 curl） | ✅ |

---

## 2. 一局的完整时序

```
DEALING   四家各 39 张（单播 game.dealt，只发自己那份）
   ↓
DECLARE   仅第一局：12s 窗口，1 张大王亮主、2 张反主；无人亮主→重发（≤5 次）→ 底牌兜底
   ↓
BURY      庄家收底 45 张，埋 6 张；埋大王要广播「XX扣了N个大王」
   ↓
KOUWANG   15s 扣王窗口：手上大王可扣进底牌，系统按从小到大退还同样张数；闲家先补
   ↓
PLAYING   39 墩；庄家先出；超时 60s 自动出最小合法牌
   ↓
SETTLING  120 线判胜负、抠底翻倍、升级 1 级或 3N 级、积分 ±10/级
   ↓
        未打过 A → 6 秒后自动开下一局（主花色沿用）
        已在 A 级赢下 → FINISHED
```

**关键规则落点**（对应 `docs/00-规则冻结-v1.md`）：

- 抠底**只影响是否升级，不影响庄权**；庄家方胜（含被抠底）→ 盟友当庄，闲家胜 → 庄家下家当庄。
- 底牌有 N 个大王时升级 **3N 级且覆盖**常规升级，不是累加。
- 摘星局胜负必须同时满足「120 线」与「抠底/保底」两个条件，缺一不升级。
- 光头确认关闭（用户 2026-12-16：光头就是 0 分，没有特殊规则）；拖拉机/甩牌/进贡还贡/级牌反主一律不实现。
- 反主主花色锚点 = 反主亮出的大王里发牌顺序最后一张（`declare.trumpAnchorForCounter = "lastDealtBigJoker"`，用户 2026-12-16 确认），其后第一张非王牌定花色，与客户端提交顺序无关。

---

## 3. 文件树

```
server/
├─ src/
│  ├─ index.ts               # 启动、优雅退出、信号处理
│  ├─ config.ts              # 环境变量 → 强类型配置（含默认值）
│  ├─ log/logger.ts          # JSON 日志 + 敏感字段打码
│  ├─ protocol/
│  │  ├─ errors.ts           # 错误码 + 对外中文文案
│  │  └─ envelope.ts         # 帧信封校验、字段读取器
│  ├─ security/
│  │  ├─ crypto.ts           # token / scrypt 密码 / 房间码
│  │  └─ ratelimit.ts        # 固定窗口限流、失败锁定、帧速守卫
│  ├─ db/sqlite.ts           # 建表、房间快照、会话、归档、清理
│  ├─ rooms/
│  │  ├─ room.ts             # 房间状态机 + 可见性视图 + 对局挂载 + 看门狗
│  │  └─ manager.ts          # 房间表、建房/进房/恢复、空闲回收、巡检 tick
│  ├─ game/                  # 规则引擎：纯函数、无 IO
│  │  ├─ cards.ts            # 牌与牌 id、分牌分值、按 id 取牌
│  │  ├─ rules.ts            # rules.config.json 强类型加载
│  │  ├─ trump.ts            # 主牌分级、大小比较、本墩权重
│  │  ├─ pattern.ts          # 单/对/三张识别
│  │  ├─ deal.ts             # 可复现洗牌、逐张轮发、底牌
│  │  ├─ declare.ts          # 亮主/反主校验、主花色推导
│  │  ├─ follow.ts           # 跟牌合法性（花色/张数/毙/垫）
│  │  ├─ trick.ts            # 一墩结算
│  │  ├─ score.ts            # 墩分、底分、抠底
│  │  ├─ settle.ts           # 升级判定表 + 积分 + 庄家轮转
│  │  ├─ zhaixing.ts         # 埋底、扣王、由小到大退还
│  │  ├─ autoplay.ts         # 托管：最小合法牌 / 自动埋底
│  │  └─ session.ts          # 【阶段3】单局会话：五阶段驱动 + 按座位出帧
│  ├─ ws/
│  │  ├─ handlers.ts         # 帧路由（协议实现）
│  │  └─ server.ts           # HTTP/HTTPS + WS/WSS、心跳、限流、连接生命周期、对局巡检
│  ├─ healthcheck.ts         # 【阶段6】容器 healthcheck（fetch /healthz，不依赖 curl）
│  └─ tools/
│     ├─ selfcert.ts         # 【阶段6】自签证书 + pin.txt（ECDSA P-256，SAN 可配）
│     └─ db-backup.ts        # 【阶段6】backup（在线热备）/ verify（integrity_check + 行数）
├─ config/rules.config.json  # 运行时规则配置（与 docs/ 同步）
├─ test/
│  ├─ room.test.ts           # 19 个房间/安全/机器人补位单测
│  ├─ game.test.ts           # 37 个规则引擎单测
│  ├─ session.test.ts        # 20 个对局流程单测
│  ├─ tls.test.ts            # 8 个 wss/TLS 单测（同端口 http 426、wss 握手、指纹正反向、明文拒绝）
│  └─ tools.test.ts          # 2 个 selfcert / db-backup 单测
├─ scripts/smoke.mjs         # 4 客户端端到端冒烟（真打一手）
├─ scripts/ui-bots.mjs       # 模拟器装机联调：3 个协议机器人陪打（自动埋底/扣王/出牌）
├─ scripts/ui-driver.mjs     # 模拟器装机联调：adb+uiautomator 驱动真机 App 点选牌桌
├─ scripts/ui-solo-driver.mjs # 0.6.1 单人机器人测试：纯 UI 自动出牌驱动（配合内置机器人打完整局）
├─ Dockerfile
├─ docker-compose.yml
├─ .env.example
├─ .dockerignore
├─ tsconfig.json
└─ package.json
```

---

## 4. 依赖与运行

运行：`node >= 20`、`better-sqlite3`（预编译二进制，无需本机编译）、`ws`、`dotenv`。
开发：`typescript`、`tsx`、`vitest`、`@types/*`。

```bash
npm install
cp .env.example .env          # Windows: copy .env.example .env
npm run build
npm start                     # 监听 0.0.0.0:8080
```

开发模式：`npm run dev`　　健康检查：`curl http://127.0.0.1:8080/healthz`（明文，仅内网调试）
生产/公网：按 `.env.example`（`PORT=8080` + `TLS_CERT_FILE`/`TLS_KEY_FILE`）→ `curl -sk https://127.0.0.1:8080/healthz`

---

## 5. 测试

**单元测试：79 个，实测全绿（2026-12-16 复跑 4.5s）**

```bash
npm test
```

- `test/room.test.ts`（14）：座位分配、满员、密码错误、越权开局、踢人、解散、视图不泄露、token 重连、重启恢复、哈希、限流、爆破锁定。
- `test/game.test.ts`（37）：162 张/300 分守恒、发牌可复现、主牌七级次序、副级牌同级相等、牌型、跟牌四分支、一墩结算、亮主四路径、反主锚点（发牌顺序最后一张大王，与提交顺序无关）、升级六组合、摘星补牌。
- `test/session.test.ts`（18）：发牌不重不漏、亮主定花色、反主夺庄（倒序提交仍按最后一张大王定花色）、无人亮主重发与兜底、非第一局沿用主花色（开局的 `game.dealt` 就带 `trumpSuit`，直接进埋底）、埋底 45→39、埋王公告、摘星张数不变、重复提交拒绝、非本人回合/非本人牌/错花色拒绝、散牌不能领出、39 墩跑完且分数守恒 300、结算与 120 线一致、60 秒托管、整桌卡死判定。
- `test/tls.test.ts`（8）：**阶段 6**——selfcert 生成的证书可被 `X509Certificate` 解析（SAN 含 IP/DNS、自签校验通过、指纹 = base64(sha256(SPKI))）；SAN 写错（非 IPv4）直接报错；只设 `TLS_CERT_FILE`/`TLS_KEY_FILE` 之一启动前报错；都不设走明文；都设则 tls 生效；https 同端口 `/healthz` 返回 `tls:true` 且受信任客户端 wss 握手后 `hello → hello.ok`；证书不被系统 CA 信任时连不上（换另一张证书的 CA 去连 A 也连不上）；证书与私钥不匹配时起服明确报错。
- `test/tools.test.ts`（2）：**阶段 6**——服务端保持打开（WAL）时 `db-backup backup` 出的文件完整可读（房间/会话都在、`integrity_check=ok`）；`verify` 对不存在的文件报错。

**端到端冒烟：真打一手**

```bash
# 另开窗口先 npm start
node scripts/smoke.mjs
```

实测输出：

```
[start] 阶段=DECLARE
[dealt] 手牌=39/39/39/39
[privacy] 他人帧中未出现我的手牌 ✓
[declare] 座位=0 大王数=1
[trump] 主花色=D 庄家=0 原因=declare
[bottom] 庄家手牌=45
[bury] 埋底 6 张完成，进入 KOUWANG
[zhaixing] 四家均不扣王，进入 PLAYING
[play] 座位=0 牌数=1 剩余=38
[guard] 非当前回合出牌被拒 -> ERR_NOT_YOUR_TURN
[reconnect] 座位=0 阶段=PLAYING
[reconnect] 手牌=38 当前墩已出=1
冒烟通过 ✅
```

**重启恢复（实测）**：同 `DB_PATH` 再启动 → `rooms.restored count=1`。
进行中的一局会被作废（手牌不落盘），房间回 `WAITING` 并广播 `game.aborted`。

---

## 6. Docker 部署（完整步骤见 `../docs/deploy.md`）

> 阶段 6 起：**公网必须开 wss**；内测统一单端口 **8080**（不用域名、不开 80/443）。`.env.example` 默认已配好 `PORT=8080` + `TLS_CERT_FILE=/app/certs/server.crt` + `TLS_KEY_FILE=/app/certs/server.key`，
> 先用自签证书工具生成 `server/certs/{server.crt,server.key,pin.txt}` 再起容器。

```bash
# 在仓库根目录先生成证书（二选一）
./scripts/gen-cert.sh --out server/certs --san IP:<公网IP>,IP:127.0.0.1,DNS:localhost
node server/dist/tools/selfcert.js --out server/certs --san IP:<公网IP>,IP:127.0.0.1,DNS:localhost

cd server
cp .env.example .env
mkdir -p data backups
docker compose up -d --build
docker compose ps                                  # 等 healthy
curl -sk https://127.0.0.1:8080/healthz           # {"ok":true,"rooms":0,"uptimeMs":…,"tls":true}
docker compose logs -f --tail=50
```

- 只暴露 `${PORT}`（默认 8080，与 `.env.example` 一致）一个端口，不要改 80/443；安全组只放行 22 + 8080（见 `../docs/deploy.md` §1.1）。
- 卷：`./data → /app/data`（SQLite）、`./certs → /app/certs:ro`（自签证书）、`./backups → /app/backups`（在线备份目录）。
- SQLite 落在宿主机 `./data/huolong.db`，容器重建不丢。
- `mem_limit: 512m`，1 核 1G 机器可跑；healthcheck 走容器内 `node dist/healthcheck.js`，不额外装 curl。
- 备份：`../scripts/backup.sh`（容器在跑自动走 `docker compose exec`，否则走本机 node）；回滚：`../scripts/restore.sh <备份文件>`。
- 阶段 6 验证过的等价命令：`docker compose exec -T huolong-server node dist/tools/db-backup.js backup /app/data/huolong.db /app/backups/huolong-<TS>.db`。
- 运维排障、迁移 Runbook、APK 打包签名：`../docs/deploy.md`。

---

## 7. 验收清单（阶段 3）

| 项 | 判定方式 | 结果 |
|---|---|---|
| 手牌隔离 | 只有本人收到 `game.dealt.hand`；他人帧里搜不到我的手牌 id | ✅ |
| 服务端权威 | 非本人回合、非本人牌、错花色、散牌领出、重复提交 全部被拒并返回对应错误码 | ✅ |
| 阶段不可跳跃 | `BURY` 只有庄家能埋、`KOUWANG` 只有窗口内能扣、`PLAYING` 必须按墩走 | ✅ |
| 连局 | 一局结束 6 秒自动开下一局，主花色沿用、庄家按结果轮转、级别进位 | ✅ |
| 计分守恒 | 闲家墩分 + 庄家墩分 + 底分 = 300 | ✅ |
| 超时 | 单回合 60s 托管；整桌 180s 无进展作废本局 | ✅ |
| 断线 | 掉线转托管继续打；带 token 重连拿回座位 + 手牌 + 当前墩 | ✅ |
| 手牌安全 | SQLite 快照中不含手牌、不含密码明文、日志全部打码 | ✅ |

---

## 8. 协议速查（详见 `../docs/01-通信协议-v1.md`）

客户端 → 服务端：
`hello` `room.create` `room.join` `room.ready` `room.start` `room.kick` `room.dissolve` `room.leave` `room.sync`
`game.declare` `game.bury` `game.zhaixing` `game.zhaixing.skip` `game.play` `ping`

服务端 → 客户端：
`hello.ok` `session.issued` `room.state` `room.finished` `room.kicked` `room.dissolved`
`game.dealt` `game.declareWindow` `game.declared` `game.trumpDecided` `game.redeal`
`game.bottomTaken` `game.buried` `game.buryNotice`
`game.zhaixingWindow` `game.zhaixingSubmitted` `game.zhaixingResult` `game.zhaixingRejected`
`game.turn` `game.played` `game.trickEnd` `game.settled` `game.sync` `game.aborted` `game.playerAuto`
`error` `pong`

```json
{ "v": 1, "type": "game.play", "seq": 7, "ts": 1734000000000, "data": { "cards": ["0-S-3"] } }
```

---

## 9. 阶段状态

| 阶段 | 内容 | 状态 |
|---|---|---|
| 1 | 房间、连接、重连、限流、脱敏 | ✅ 已完成并实测（14 单测） |
| 2 | 规则引擎（发牌/主牌/牌型/跟牌/比大小/计分/升级/摘星） | ✅ 37 单测 |
| 3 | 对局流程接入 WS（发牌→亮主→埋底→扣王→39 墩→结算→连局） | ✅ 18 单测 + 端到端冒烟 |
| 4–5 | Android 客户端（骨架 → 牌桌与出牌交互） | ✅ 见 `../android/README.md`（v0.6.0 现为 wss） |
| 6 | wss/TLS、自签证书、在线备份、迁移演练、release 打包、部署文档 | ✅ 阶段 6 完成：本服 79 单测；`tls.test.ts` 8 / `tools.test.ts` 2；部署手册 `../docs/deploy.md`；实测记录 `../docs/05-迁移演练记录.md` |
| 6.1 | 内置机器人补位（单人测试）、Android 0.6.1 | ✅ 服务端 86 单测（room 19 / session 20 / game 37 / tls 8 / tools 2）；腾讯云 0.6.1 镜像重新部署 healthy；模拟器 APK 0.6.1 单人带 3 机器人整局实测（`../docs/screens/bots-e2e/report.json`） |

调试时可用 `ALLOW_DEV_COMMANDS=1` + `room.reset` 把房间打回 `WAITING`。
生产环境 **必须** `ALLOW_DEV_COMMANDS=0`。