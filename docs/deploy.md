# 大同攉龙 · 部署与交付手册（内测版 · 单端口 8080）

> 适用版本：**Android `0.24.0 (versionCode 39)` + 服务端 `0.14.1`**，产物 `dist/datong-huolong-0.24.0-release.apk`（16,627,674 字节，SHA-256 `A4DCEE4BC53E33AE943FBCF5D6AA9F257E512027068DA63E9A279FA956EACFE3`），部署于阿里云 ECS `wss://123.57.244.99:8080`（自签证书公钥指纹 `sha256/S8MvuAjgQ9PDVIshIgui590rxe49u3nDFDeu/iKJBzY=`）。
> ㉚ **0.24.0 + 服务端 0.14.1（2026-12-28）三套 UI 方案变主题 + 登录修复 + 4 人实时连麦 + 10 个自由联机公共房 + 阿里云重部署**：① **三套主题自由切换**：`wood` 晋北牌室·木案手作（默认）/ `paper` 大同古城·纸本明信片 / `lamp` 灯下牌局·高对比大字，`Theme.kt`/`TableSkin.kt`/`Common.kt` 三套色板与牌桌背景，`ThemePickerDialog.kt` 方案一/二/三徽章与即时预览，大厅「主题」+ 牌桌「换主题」入口，旧主题 id 自动映射；② **登录问题**：旧 `sessionToken` 被 `ERR_SESSION` 拒绝时客户端清 token 并在同一连接立即重发无 token `hello`，不再卡 11 秒超时；③ **4 人实时连麦**：`LiveVoiceEngine` 8kHz PCM16 640B/40ms、`voice.live.join/leave/frame`、`room.state.liveSeats`，服务端仅中继同桌其他座位不回放、不落库，帧长与 32 帧/秒/座限速；牌桌/等待房连麦开关/静音/状态/座位「连麦」徽章，按住说话时自动暂停连麦并保留 `GAME_VOICE` 语音消息；④ **自由联机 10 公共房**：`PUBTA…PUBTK` 无密码「自由牌桌 1…10」、`room.publicList/joinPublic`、`/healthz` 增加 `publicRooms/publicWaiting`；大厅公共牌桌面板 3 秒刷新、空闲桌一键进入、不可解散、空桌复位；⑤ **0.14.1 热修**：公网探针发现公共房等待态断线永久占座，`Room.tick()` 清理离线超 45 秒真人座位；服务端 typecheck / **142/142** 单测 / build 全过，公网探针 **14/14 PASS**，`/healthz` `rooms:14,publicRooms:10,publicWaiting:10,tls:true`；升级包 `deploy/aliyun-0.14.1/huolong-update-0.14.1.zip` 已部署至 ECS `i-2ze34qpjgf1t5or96b7p`（`C:\huolong`，备份 `backups/before-0.14.1`）；⑥ Android 单测 **116/116**、Release 构建/签名通过，详录见 `docs/08-0.24.0与0.14.1交付记录.md`。
> 历史版本：服务端 `0.13.0` 部署于阿里云 ECS `wss://123.57.244.99:8080`，Android `0.23.0 (versionCode 38)` 产物 `dist/datong-huolong-0.23.0-release.apk`（16,594,906 字节，SHA-256 `6A31D154A630EC478286A291B86E9AA776B4BAE83337FD1DB44CC02E4CA1800F`）。
> ㉙ **0.23.0 + 服务端 0.13.0（2026-12-28）UI 复核修复 + 局内语音 + 阿里云 ECS 迁移**：① **UI 复核修复**：`TableInfoDialog` 改 `internal` + `decorFitsSystemWindows=false` + `safeDrawing` 单次 inset + `BoxWithConstraints` 按屏高算滚动区（默认上限 480dp）+ 底部「↕ 上下滑动查看全部」，修复设置页底部被裁且无法滚动；`ThemePickerDialog` / `GameMenuDialog` / `ChatDialog` 加最大高度与滚动；`RulesDialog` 重写复用 `TableInfoDialog` 自适应外壳；设置胶囊加高并接主题 token；② **局内语音（0.23.0 / 0.13.0）**：按住说话、松开发送，AMR-NB 8kHz、单条最长 10s，`game.voice` 帧（base64），服务端校验 `audio/amr` + `#!AMR\n` 头 + 25B–30KB + 时长 300–10000ms + 900ms/30s 最多 6 条限速，仅广播同桌不落库；设置页与「更多」菜单可开关（默认关），首次开启申请 `RECORD_AUDIO`，关闭不自动播放/不补播；`MAX_FRAME_BYTES` 默认 65536；服务端单测 **136/136**，新增 `voice.test.ts` 4 项；③ **Android**：`versionCode 38 / versionName 0.23.0 / CLIENT_VERSION=android-0.23.0`，单测 **116/116**，Release 构建与 v2 签名通过，默认服务器改为 `wss://123.57.244.99:8080` + 新指纹；④ **阿里云部署**：ECS `i-2ze34qpjgf1t5or96b7p`（Windows Server 2022，北京，公网 `123.57.244.99`），升级前备份 `C:\huolong\backups\backup-before-0.13.0.zip`；部署后计划任务 `HuolongServer`（SYSTEM，开机启动，纯 cmd 守护循环，退出 3s 自动重启）运行 0.13.0 + TLS，`/healthz` → `{"ok":true,"rooms":0,"uptimeMs":…,"tls":true}`；升级包 `deploy/aliyun-0.13.0/huolong-update-0.13.0.zip` 与 `dist/server-0.13.0-update.tgz`；详录见 `docs/07-阿里云ECS部署记录-0.13.0.md`。
> ㉘ **0.22.0（2026-12-28）UI 改进方案落地：默认 A「墨玉鎏金」+ 大厅「主题」即时切换 B「大同灯会」/ C「云冈石青」**（仅 Android 客户端，兼容服务端 0.12.1，服务端未改动）：① **动态主题引擎** `ui/Theme.kt` 重写——`BackdropStyle { MOJING, LANTERN, STONE }`、`HuolongScheme` 三套色板（`MoJingScheme` 墨绿 #071A15/#0B231C + 黄铜金 #E6B85C + 朱砂 #B8453B；`DengHuiScheme` 夜色 #0A141C/#101C24 + 琥珀金 #F2A93B + 朱砂 #C83E33；`ShiQingScheme` 宣纸 #E9E0CF/#F3EDE0 + 石青 #2E5D6B + 赭金 #C79A4F，深色 HUD 面板保读），`HuolongPalette` 改为 Snapshot state 动态调色板（保留旧字段 getter + 新增面板/按钮语义/牌桌文字 `OnTable*`/背景文字 `OnBackdrop*`/牌面 `CardPaper*` 等 token），`HuolongTheme(scheme)` 按 light/dark 生成 Material `ColorScheme`，`TableBackdrop` 按画风绘制 A 墨绿菱格金框 / B 夜色灯影+城楼剪影 / C 宣纸纤维+云冈山形线稿，`OrnamentCard`/`GoldDivider` 同步；② **主题选择与持久化**：新增 `ui/ThemePickerDialog.kt`（三张主题卡：迷你牌桌预览 Canvas + 色板圆点 + 使用中角标，点选即时切换不关弹窗，底部「完成」，滚动区限高 360dp）；`ui/HuolongRoot.kt` 根组合阶段 `HuolongPalette.bind(theme.scheme)` 同步绑定，主题切换不重建页面、弹窗与输入状态保留；`data/GameStore.kt` themeId 默认 `mojing`、旧存档 `classic/loess/greatwall/apricot` 归一化为 `mojing`，`data/Prefs.kt` 默认改 `mojing`；③ **大厅重做** `ui/LobbyScreen.kt`：去「框套框」，改为「龙」印章品牌区 + 入口条（战绩 / 主题·当前名 / 规则 + 横竖屏 / 断开）+ 昵称条 + NoticeBar + 创建/加入双入口卡（GoldButton/SecondaryButton）+ 公告条 + 战绩弹窗 + 主题弹窗；④ **全屏主题适配**：`ui/TableSkin.kt` 三套牌桌背景 + `CounterStrip` 主题面板；`ui/TableCompact.kt` 座位胶囊/状态/手牌区；`ui/Common.kt` 新增 `friendlyNoticeText` 中文错误提示与 `SecondaryButton`，NoticeBar/GoldButton/GhostButton/OrientationToggle 主题化；`ui/GameTableScreen.kt` 顶栏/信息胶囊/按钮语义（`PillKind.Action`：A/B 朱砂、C 赭红）/手牌信息行/轮次牌/中央状态/吐司/菜单/弹窗/结算及紧凑横屏续局面板统一深色面板；`ui/RoomScreen.kt` 顶栏标题、玩法切换胶囊（深色胶囊底）、房间信息条、座位卡、邀请弹窗；`ui/ConnectScreen.kt` 品牌区与输入框配色（C 浅色主题下输入框仍深色面板浅字）；`ui/CardCounterView.kt` 内部网格/统计/整理提示换主题 token；`ui/RulesDialog.kt` 弹窗底色 token；`ui/CardViews.kt` 牌面纸张/描边/墨色接主题 token；⑤ **版本/测试/产物**：`build.gradle.kts` versionCode 37 / versionName 0.22.0，`Protocol.kt` `CLIENT_VERSION=android-0.22.0`；`gradle --offline testDebugUnitTest assembleRelease` **BUILD SUCCESSFUL**，Android 单测 **116/116**（13 类，0 失败/0 跳过）；`aapt2` 确认 `com.datong.huolong` versionCode 37 / versionName 0.22.0，`apksigner verify` 通过（证书 SHA-256 `0affe200…afbe638444` 同旧版）；APK `dist/datong-huolong-0.22.0-release.apk`（**16,578,486 字节**，SHA-256 `74B9774E766DA3E3EFE2F41C7FC469E9600ACF040B01F3ED97C2C15EBB2755C0`）。备注：本机无模拟器/真机在线，未做实机截图点验；已完成编译、单测、Release 构建与三套主题静态配色审计（浅色 C 主题直落纸面的文字均改用 `OnBackdrop*`/`OnTable*` token，紧凑续局区加独立深色面板）。
> ㉗ **0.20.2（2026-12-20）界面修复：记牌器点数/级牌、横屏轮次牌与记牌条重叠、房间左侧房主/机器人名字两排重叠**（仅 Android 客户端，兼容服务端 0.12.1）：① **记牌器**：`data/CardCounter.kt` 新增 `counterLevelLabel(level)`，`ui/CardCounterView.kt` 级牌行显示「级X」、顶栏/`TableSkin.counterCells` 也显示「级X」；记牌网格由固定 14dp 行高改为 `heightIn(min=20.dp)` 自适应，行/格全部显式 `lineHeight`、`maxLines=1`、`softWrap=false`，标签列 42dp、数字格 36dp×20dp，行距 2dp；`StatTile`/`KeyChip` 同步加行高与 `heightIn(min=25.dp)`；`GameTableScreen.TableInfoDialog` 改 `BoxWithConstraints` 按当前可视高度（`maxHeight - 82dp`）限制滚动区，横屏矮屏可完整滚动看全；② **横屏「第 N 轮」与记牌条重叠**：`GameTableScreen.TableBox`（H/HL）与 `TableCompact.CompactTableBox`（HC）把 `CounterStrip` 与 `RoundPlaque` 放进左上同一个 `Column` 顺序竖排（间距 H/HL 5dp、HC 3dp），不再各自固定 top padding，记牌条字体放大时轮次牌自动顺延；`TableLayoutSpec` 更新 `roundPlaqueTop`（H/HL 38f、HC 27f）、新增 `counterStripTopDp`/`counterStripHeightDp`，`counterStripWidthDp` 计入「级X」加宽；`TableLayoutSpecTest` 新增 `landscapeRoundPlaque_sitsBelowCounterStripWithPositiveGap` 断言轮次牌在记牌条下方至少 3dp（H 留 6、HC 留 4）；③ **房间左侧房主/机器人名字两排重叠**：`RoomScreen.kt` 座位区每排改为 `Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min))` + `SeatCard(fillMaxHeight())` 等高，排间距 6→8dp；`SeatCard` 内容 `fillMaxWidth + heightIn(min=56dp)`，昵称行 `fillMaxWidth + heightIn(min=20dp)`、昵称 `lineHeight=17sp + softWrap=false`、状态行 `weight(1f)+lineHeight=13sp` 单行省略、列间距 2dp；`MiniBadge`/移出按钮显式行高；游戏内 `SeatTile` 与 `CompactSeatSide` 昵称/角色补 `softWrap=false`、居中与 1dp 行距；④ **版本/测试**：`build.gradle.kts` versionCode 34 / versionName 0.20.2，`Protocol.kt` `CLIENT_VERSION=android-0.20.2`；`CounterStripTest` 断言级牌格标签为「级5/级K/级7」；`gradle --offline testDebugUnitTest assembleRelease` **BUILD SUCCESSFUL**（单测 **99/99**，12 类，0 失败/0 错误）；`aapt2` 确认 `com.datong.huolong` versionCode 34 / versionName 0.20.2，`apksigner verify` 通过（证书 SHA-256 `0affe200…afbe638444` 同旧版）；APK `dist/datong-huolong-0.20.2-release.apk`（**17,296,134 字节**，SHA-256 `A1A95B51B22A691A784E418200EE088C80A4B6D8212343C7FB36F396E0FD4FD1`）。备注：本版未新起模拟器实机点验，布局由单测与 Compose 顺序布局保证。
> ㉖ **0.20.1 + 服务端 0.12.1（2026-12-20）修复「打 3 拿 3 大王没点扣王还能开局」**：用户反馈房主第一局拿 3 个大王、没点「全扣」仍进入出牌。原因是 0.12.0 在扣王 15 秒窗口到点时对未表态在线玩家也执行了「超时代扣全部大王」并随后开局。修复：① **服务端 `session.ts`**：打 3 速升下，新增 `onKouwangTimeout`——窗口到点若仍有在线、非托管、未表态的持王玩家，**不代扣、不关窗、不进入 PLAYING**，只把窗口顺延 15 秒并广播 `game.zhaixingWindow {extended:true, waitingSeats, hint}`；`closeKouwang` 前再次校验并拒绝绕过；只有托管/离线（`isAutoPlay=true`）的持王座位才由服务端代扣全部大王；`hurryIfAuto` 在 KOUWANG 阶段收到主动托管时立即代扣该座全部大王；`beginKouwang` 提示文案改为「必须点全扣才能开始，超时不会代扣」；② **Android `GameStore.kt`**：收到 `game.zhaixingWindow(extended=true)` 且仍在 KOUWANG 时只更新 `windowDeadline`，不再把已表态玩家的 `zhaixingSubmitted` 复位；日志显示「还须扣王才能开始出牌」；`GameTableScreen.kt` 操作条文案改为「必须扣全部 N 张大王才能开始出牌（超时不会代扣）」/「已选全 N 张，点『全扣』后才能开始出牌」；`RulesDialog.kt` 同步规则说明；③ **版本**：服务端 `0.12.1`、`rules.config.json` configVersion `1.6.1`（`forceAllBigJokersNote` 同步）、Android `0.20.1 / versionCode 33 / CLIENT_VERSION=android-0.20.1`；④ **测试**：服务端 `npm run typecheck` 通过、`npm test` **132/132**（6 文件，退出码 0；本轮改写打 3 扣王用例并新增「在线真人 3 大王连续 3 个窗口不点仍停 KOUWANG、不代扣、点全扣才 PLAYING」「主动托管才代扣」2 条，另修一处 room 测试收尾定时器泄漏），`npm run build` 成功；Android `gradle --offline testDebugUnitTest assembleRelease` 成功（单测 98/98）；`aapt2` 确认 `com.datong.huolong` versionCode 33 / versionName 0.20.1，`apksigner verify` 通过（签名证书同旧版）；APK `dist/datong-huolong-0.20.1-release.apk`（17,279,750 字节，SHA-256 `993AA26FC1F876FF9D355E2D73920AE5BC738232825184E373BD53E73B22E524`）；⑤ **部署**：远端备份 `server-backup-before-0.12.1.tgz` + SQLite 在线备份 `backups/huolong-20261220-171101.db`（integrity ok，既有 1 房间 1 会话保留），上传 `server-update-0.12.1.tgz`（179,372 字节）并 `docker compose up -d --build`，容器 `datong-huolong-server:0.12.1` 健康运行，`/healthz` → `rooms:1, tls:true`，容器内 configVersion `1.6.1`；详细记录见 `docs/06-腾讯云轻量部署记录.md` 末尾。备注：更新后无需重开房间，重连即可；请确认房间玩法显示为「速升规则」（原规则下本就不强制扣王）。
> ㉕ **0.20.0 + 服务端 0.12.0（2026-12-20）速升规则修订：打 3 直达 J / 回退须闲家 ≥120 / 打 J·A 底牌 3 王抠底闲家直达 J / 房主自选原规则或速升规则**：① **规则口径（configVersion 1.6.0）**：`rules.fastLevel` 新增 `forceAllBigJokersTargetLevel:"J"`、`tripleJokerLaodiPromote:{levels:["J","A"],target:"J"}`、`roomSelectable:true`、`roomRuleModes`；`rules.ts` 新增 `RuleMode`、`withRuleMode`（`standard` 关闭全部速升规则，`fast` 启用）；② **打 3**：速升规则下仍强制 3 个大王全部入底（埋底最多 3 分牌、持王者全扣禁跳过、超时代扣、机器人自动全扣）；赢方应升级且底牌 3 王时不再摘星 +9 到 Q，改为赢方直接升到 J（3→J 为 8 级、积分 ±80，`upgradeReason="fast"`，`upgrade.promotion.trigger="level3-jokers"`）；若赢方已达 J 或以上则沿用摘星 3N；闲家 <120 被抠底不升级也不直达；③ **回退**：打 J/A 被闲家级牌抠底须闲家最终 ≥120（`laodi && xianWin && 最后一手含当前级牌`）才回退（J→3、A→J，庄家同座继续坐庄、`upgradeLevels=0`、`scoreChanges=[0,0]`、`matchOver=false`）；闲家 <120 不触发（打 J 庄家方不升级、盟友坐庄，打 A 庄家方在 A 级赢下即 `matchOver=true`）；④ **三王直达 J**：打 J/A 时底牌 3 个大王且闲家 ≥120 抠底成功 → 闲家方直接升到 J（低于 J 才提升，升幅按实际级差、积分 ×10，`upgrade.promotion.trigger="triple-joker-laodi"`），换闲家坐庄，优先于回退；闲家已达 J 以上则不回退、按摘星 +9 正常升级（封顶 A）；⑤ **服务端 0.12.0**：`settle.ts` 重写（`FastPromotionTrigger`、`LevelPromotion`、`SettleResult.fastPromotion`、`UpgradeReason` 增 `'fast'`），`session.ts` 按 `isForcedBigJokerLevel` 判断并写入 `upgrade.promotion`，`rooms/room.ts` 新增 `Room.ruleMode`、`setRuleMode(seat,mode)`（非房主 `not host`，仅 `WAITING/FINISHED` 可切），`ws/handlers.ts` 新增 `room.ruleMode` 帧；`package.json`/`package-lock.json` 0.12.0、`docker-compose.yml` 镜像 tag 0.12.0、`config/rules.config.json` 与 `docs/rules.config.json` 1.6.0、`docs/00-规则冻结-v1.md` 升 v1.6 改写 §9.1；`npm run typecheck` 通过、`npm test` **130/130**（6 文件，较 0.11 新增 8 条）、`npm run build` 成功；已备份远端 `server-backup-before-0.12.0.tgz` 与 SQLite 在线备份 `backups/huolong-20261220-162606.db`（integrity ok，49152 字节），上传 `server-update-0.12.0.tgz`（177,681 字节）并 `docker compose up -d --build`，容器 `huolong-server` 镜像 `datong-huolong-server:0.12.0` **Up (healthy)**，`/healthz` → `{"ok":true,"rooms":0,"uptimeMs":…,"tls":true}`，容器内配置确认 `configVersion=1.6.0` 且含 `tripleJokerLaodiPromote` / `roomSelectable`；⑥ **Android 0.20.0**：`Model.kt` `RoomState.ruleMode`（默认 `fast`）+ `fastLevel`，`Parse.kt` 解析，`Protocol.kt` 新增 `ROOM_RULE_MODE="room.ruleMode"` / `CLIENT_VERSION=android-0.20.0`，`GameStore.kt` 新增 `setRuleMode`，`RoomScreen.kt` 新增玩法选择条（房主等待页/整场结束后可切、非房主只读、开局禁用），`RulesDialog.kt` 增加 `fastLevel` 参数按玩法只展示对应规则（标题「原规则/速升规则」），`LobbyScreen.kt` 调用改 `RulesDialog(fastLevel = true)`，`HandRules.kt` 埋底提示改 3→J，`GameTableScreen.kt` 打 3 结算说明按玩法显示 3→J 或原规则 3→Q，`build.gradle.kts` versionCode 32 / versionName 0.20.0；先因 `LobbyScreen.kt:208` 缺少 `fastLevel` 编译失败，修复后 `gradle --offline testDebugUnitTest assembleRelease` 成功（`HandRulesTest` 补 3→J 与原规则不限制分牌断言，单测仍 98/98）；`aapt2 dump badging` 确认 `com.datong.huolong` versionCode 32 / versionName 0.20.0，`apksigner verify` 通过（证书 SHA-256 `0affe200…afbe638444` 同旧版）；APK `dist/datong-huolong-0.20.0-release.apk`（**17,279,750 字节**，SHA-256 `9EA27CE30A41B30DE5FAF53096B506C814E5DF23C0C6874A2EE0AB3893E428F4`）；备注：本版未新起模拟器实机点验，UI/协议由编译、单测与服务端测试覆盖；详细记录见 `docs/06-腾讯云轻量部署记录.md` 末尾。
> ㉔ **0.19.0 + 服务端 0.11.0（2026-12-20）速升规则：打 3 必扣 3 大王 / 打 J 被 J 抠底回 3 / 打 A 被 A 抠底回 J**（用户在原规则上新增速升规则）：① **规则**：打 3 时全场 3 个大王必须全部入底（庄家埋底最多 3 张分牌，持王者在扣王阶段必须一次全扣、不能跳过、超时代扣，机器人/托管自动全扣，无王跳过），结算沿用摘星 3 王 +9 级从 3 直接升到 Q；打 J 时闲家赢下最后一轮且最后一手含 J（单/对/三张均可）抠底 → 庄家继续坐庄、庄家级别回 3；打 A 时闲家最后一手含 A 抠底 → 庄家继续坐庄、级别回 J（不结束整场、不算打过 A）；回退与闲家分数是否 ≥120 无关，回退局双方不升级、积分 0、`upgradeReason='rollback'`、`matchOver=false`，最后一手不含当前级牌仍按原规则结算；② **服务端 0.11.0**：`rules.ts` 新增 `FastLevelRules/fastLevel`，`settle.ts` 新增 `laodiWinningRanks`、`'rollback'`、`LevelRollback` 并在常规判定前先判回退，`zhaixing.ts`/`autoplay.ts` 支持 `maxPointCards`，`session.ts` 实现打 3 强制全扣/超时代扣/机器人全扣、埋底限分牌、最后一手点数进结算与 `settled.upgrade.rollback`；`config/rules.config.json` 升 1.5.0 新增 `fastLevel` 块与 conflictsResolved C7，`docs/rules.config.json` 同步，`docs/00-规则冻结-v1.md` 升 v1.5 追加 §9.1；`package.json` 0.11.0、镜像 tag 0.11.0；服务端 `npm run typecheck` 通过、`npm test` **122/122**（6 文件，新增 10 条）、`npm run build` 成功；已备份 `server-backup-before-0.11.0.tgz` + SQLite（`huolong-20261220-160416.db`）并上传 `server-update-0.11.0.tgz` 至 `ubuntu@101.33.228.31:~/huolong/server`，`docker compose up -d --build` 后容器 `healthy`、`/healthz` → `{"ok":true,"rooms":0,"uptimeMs":…,"tls":true}`、容器内配置含 `fastLevel`；③ **Android 0.19.0**：`Model.kt` 增 `LevelRollback/Settlement.rollback`，`GameStore.kt` 解析 `upgrade.rollback` 并输出日志/战绩，`HandRules.kt` 打 3 埋底分牌上限与扣王选满校验，`GameTableScreen.kt` 打 3 强制全扣 UI 与结算速升回退展示，`RulesDialog.kt` 新增速升规则/回退条目，`build.gradle.kts` versionCode 31 / versionName 0.19.0 / `CLIENT_VERSION=android-0.19.0`；Android 单测 **98/98**（12 类，新增 `HandRulesTest` 4 条），`assembleRelease` 成功，`apksigner verify` 通过（签名证书同旧版）；APK `dist/datong-huolong-0.19.0-release.apk`（**17,279,750 字节**，SHA-256 `A8632273BE298AA886097447F4D3EC50A6C5DA8E1E6ED8362B886F5634742BDB`，versionCode 31 / versionName 0.19.0）；详细记录见 `docs/06-腾讯云轻量部署记录.md` 末尾。
> ㉓ **0.17.0（2026-12-17）横竖屏布局优化：统一分档 TableLayoutSpec + 修遮挡跳动 + 精简顶栏/日志 toast + 结算页重排**（仅 Android 客户端，服务端仍 `datong-huolong-server:0.9.0` 未改未重部署；用户确认《大同攉龙-横竖屏布局优化方案》后实施）：① **统一分档** 新增 `ui/TableLayoutSpec.kt`：`TableBucket { V, VS, H, HC, HL }`（`landscape = w > h*1.12`；横屏高<500→HC；横屏宽≥1000且高≥600→HL；其余横屏 H；竖屏宽<380或高<720→VS；否则 V），每档一套 `TableMetrics`（牌桌、座位、出牌、轮次牌、记牌条、操作条、手牌尺寸与留白）+ `tableZones/LayoutRect` 不重叠断言；② **遮挡/跳动修复**：竖屏 V/VS 在牌桌外独立渲染 `CounterStrip(twoRows=true)` 不再压对家，轮次牌移到左上记牌条下方，自己出牌上移到铭牌上方（V 84dp/VS 78dp），横屏贴桌底；`ActionBar` 竖屏 PLAYING 固定 84dp 两行（首行状态/倒计时，次行右对齐固定三槽 提示/清除/出牌，「清除」未选牌灰显不消失），横屏/HC 单行固定三槽，非自己回合/托管时槽位保留不跳；③ **顶栏精简** `GameTopBar`：V/VS 36dp 主行 + 24dp 比分行 4 枚 InfoChip 无横滚，H/HL 32dp 单行，HC 26dp 单行，删除独立「庄」「级牌」胶囊；修正 `trumpSuit==null` 时「主 未定·级N」文案（原误为「主 一未定」）；④ **日志 toast**：去掉常驻最新日志行，PLAYING 时以 `LogToast` 居中显示最新一条约 2.2 秒；⑤ **手牌尺寸分档** `HandLayout` 新增 `twoRowMaxCardW`：V 46/60/56 gap3 fan0.12、VS 42/54/52、H/HL 50/66/62 gap3 fan0.07、HC 34/42/38 gap2 fan0.08；`HandGrid`/`CompactHandGrid` 用对应档位；⑥ **结算页重排** `SettlementPanel`：V/VS 居中限宽约 520dp 单列卡（2 列×5 行统计网格 + 底牌 6 张 + 准备区），H/HL 两栏（左 38% 底牌/说明，右 62% 两列×5 行统计网格，底部固定准备区），HC 紧凑摘要卡（关键统计格 + 底牌行）+ 面板下固定 `SettlementReadyBlock(dense=true)`；⑦ **实机回归修正**：HC 727×409dp 发现左右家出牌与侧座位竖牌轻微重叠，`sidePlayInset` 62→72dp 并补单测断言；顶栏主花色未定文案修正；⑧ **测试与实测**：Android 单测 **92/92**（11 个测试类，0 失败/0 错误，新增 `TableLayoutSpecTest` 9 条 + `HandLayoutTest` 两行封顶等 3 条），`assembleRelease` 成功；Androidbox Main（Android 16）实测 V 720×1280dp、VS 360×640dp（亮主未定态「主 未定·级3」+ 39 张扣王两行不裁切）、HL 1280×720dp、HC 727×409dp 四档出牌与结算全流程（房 F8A7ZZ / A7JBKT，P1+3 机器人），截图 `docs/screens/v170/`（11 张 + report.json）；APK `dist/datong-huolong-0.17.0-release.apk`（17,333,298 字节，versionCode 29 / versionName 0.17.0，`aapt` 包名 `com.datong.huolong` minSdk24/targetSdk35，`apksigner verify --print-certs` 通过，证书 SHA-256 `0affe200…afbe638444` 同旧版）；⑨ 已知限制：真机未实测；VS 360×640dp 已实机测亮主/扣王阶段（未单拍 VS 结算），中等横屏 H 档（如 823×411dp）由同组件与单测覆盖未逐一实拍；服务端未改。
> ㉒ **0.16.0 / 0.16.1（2026-12-17）续局防卡 + 房主自动续局开关 + 台词按抖音口语重写 + seed-audio 大同话语音包**（服务端同步升 `datong-huolong-server:0.9.0` 已部署）：① **续局修复（方案二为主 + 房主可开自动续局）**：结算 SETTLING 阶段 20s 内未准备者一律自动准备（离线真人转 AI 托管代打），20s 到点自动开下一局，不会再卡在结算页；房主可在结算页点「自动续局 · 开/关」胶囊（协议 `room.autoNext {on}`），开启后所有人在结算页约 12s 自动进入下一局、按钮变「立即继续」，关闭仍按 20s 兜底；`room.state` 顶层新增 `autoNext / readyDeadline / autoNextDeadline`，客户端每 250ms 按服务端时钟刷倒计时，座位区分「机器人 / 已离开·托管 / 已准备 / 托管中 / 未准备」，并显示「4 家准备好立即开下一局（机器人自动算准备好）· N 秒后自动准备」或「已开自动续局：N 秒后自动开下一局，点下方按钮立即继续」；② **断线重进补结算**：服务端 `Session.settledFrame` 缓存结算并在 `syncFrames(seat)` 末尾补发 `game.settled`，客户端 SETTLING 且 `settlement==null` 时 700ms 后自动发 `room.sync`，界面显示「正在同步本局结算（断线重进也会自动补上）」；③ **语音**：`scripts/voice-lines.json` 57 键按抖音攉龙口语重写（报牌短句「对二！」「俩大王！」「流星三！」「单三！」「杀啦！」「溜啦！」「跟上！」「就剩一张啦！」等），四套 `assets/voice/{cm,cf,dm,df}` 24kHz 单声道 16bit 共 228 条 8,758,032 字节；其中 `dm/df` 用本地技能 `seed-audio` 的 `text_to_audio_plus` / `audio_to_audio_plus` 按晋语大包片大同城里口音重生成（中年男声粗厚豪爽 / 中年女声亮堂爽利），`scripts/trim-voice.py` 重写去噪点与压停顿，来源短链留档 `scripts/_a2a_urls.json`；`cm/cf` 为 edge-tts 普通话过渡语音；④ **语音与 BGM**：播报时 BGM 自动压低（0.55→0.24，播完 0.9~1.8s 恢复）；⑤ **实测**：Android 单测 80/80、服务端 100/100；Androidbox 房 VJVD6T 实测连打 4 局——第 1/2 局结算不点键约 20s 自动进下一局，第 3 局结算点开「自动续局 · 开」约 12s 自动进第 4 局；截图 `docs/screens/v160/`（11 张）；APK `dist/datong-huolong-0.16.1-release.apk`（17,300,530 字节，versionCode 28，SHA-256 `60B76BAEC6439FD7872E6E752B173025BF5B39468F6309C9AE379D200DF39CFC`，`apksigner verify` 通过）；详细部署记录见 `docs/06-腾讯云轻量部署记录.md` 末尾「服务端 0.9.0 + 客户端 0.16.0 / 0.16.1」；⑥ 已知限制：seed-audio 为提示词驱动合成语音，仍非大同本地真人录音且无法人耳试听，如听感仍不满意可用大同本地亲友按 `voice-lines.json` 57 条同名 WAV 覆盖 `android/app/src/main/assets/voice/dm|df` 即可热替换重打包。
> 目标：一台**没有域名、没有备案、只有公网 IP** 的免费云服务器，**只开放 SSH(22) + 业务端口 8080**；
> 8080 上同端口提供 `https + wss`（自签证书 + App 侧公钥指纹固定），**不开 80/443、不提供公开网页**；
> 从空机到四人能打 ≤ 30 分钟；免费服务器到期能按 §10 迁到新机。
>
> 说明：云机 + docker compose 已在腾讯云轻量实跑（见 `docs/06-腾讯云轻量部署记录.md`）；本机另有 Node 等价演练：
> ① 单端口 8080 + TLS 起服 `/healthz` 返回 `tls:true`（2026-12-16 复验）；
> ② 本机迁移演练（`docs/05-迁移演练记录.md` 一、）③ BlueStacks 模拟器装 release APK 走 wss 从连服打到结算（同文档 二、）。
> ④ 0.6.1 新增「机器人补位」：单人建房 → 一键补满 3 个内置机器人 → 自动亮主/埋底/出牌打完整局，实测记录见 §8 第 14 项与 `docs/screens/bots-e2e/report.json`。
> ⑤ 0.6.2 只改 Android 客户端（横竖屏切换、美术重做、连接超时/取消、回合震动提醒、规则速查、自适应图标），实测见 §8 第 15 项与 `docs/screens/v062/`。
> ⑥ 0.6.3 新增「提示出牌」「语音播报」「邀请好友」，并修复首局结算后短暂无人在线导致停局不续打的 BUG（服务端结算后 5 秒宽限重试、最多约 2 分钟 + `room.nextRound` 手动/兜底续开）；服务端同步升 0.6.3 并已重新部署到腾讯云，实测见 §8 第 17 项与 `docs/screens/v063/`。
> ⑧ **0.6.5（2026-12-16）**：① 第一局改为**发牌过程中亮主**——服务端把整副牌洗好后按每家每批 3 张逐批下发（13 批约占 12s 亮主窗口的前 70%，即约 8.4s），`game.dealt` 带 `reason:"new"/"deal"`、`dealing`、`progress`，发牌途中即可用大王亮主/反主；到点无人亮主整副重发；后续局沿用主花色仍瞬时发完；② P0/P1 补齐：本墩最大牌「大」角标（`game.played.currentLeaderSeat`）、显式「托管/取消托管」（`room.auto`，托管中点击遮罩取消）、结算页原因徽章与扣王行、顶栏「看分/上轮/看底/快语/设置」、设置拆分背景音乐/游戏音效/语音播报/大同方言语音、规则页改三栏并标注「流星」别名、快捷短语 `game.chat` 同桌广播。服务端 `datong-huolong-server:0.6.5` 已部署，90 个服务端单测全过，APK `dist/datong-huolong-0.6.5-release.apk`（versionCode 13，SHA256 `D3A09F9463AF8C74495F2AFBE745EC7DC8C2E14D4DE778294D0CA47705D1C093`）。
> ⑩ **0.6.7（2026-12-16）修复模拟器实测的牌桌界面混乱**：① 两行叠放手牌启用紧凑牌面（只显示左上角点数花色，隐藏中央大花色与右下倒角，主牌仍用金底金边），非可选牌透明度由 0.38 提到 0.62；② 横屏牌桌与手牌列权重从 1.22:0.95 调为 1.05:1.12 并预留 4dp 安全边，手牌不再冲出右边缘；手牌区改为顶部对齐；③ 竖屏顶栏拆两行：第一行房间码+横屏+离开，第二行功能键横向滚动，标题不再折成三行；④ 竖屏牌桌改为 weight 自适应填充，手牌区固定 158dp 两行贴底，消除手牌下方大片空白。已在 BlueStacks 0.6.7 横竖屏实机截图复核（`docs/screens/v067/`）。APK `dist/datong-huolong-0.6.7-release.apk`（versionCode 15，9,959,658 字节，SHA256 `A884DCE8F799C968125906EFE35B778A2CCB61FCDEE4E168D02874535F427ED4`）；服务端未改仍为 `0.6.5`。
> ⑪ **0.6.8（2026-12-16）牌桌布局重做与界面美化**：学习同城游/QQ 攉龙的四家围桌结构——① 横屏改为整屏牌桌在上、手牌托盘贴底两行全显（39 张时 20+19，48×68dp 大牌面不叠压不滚动），操作栏（提示/清除/出牌）紧贴手牌上方；② 竖屏同一结构纵向排布，顶栏改为房间码+阶段+「更多」，次行横滑信息条，底部圆角托盘内两行紧凑手牌；③ 功能键收进「更多」菜单（看分/上轮/看底/托管/快语/设置/规则/切换横竖屏/离开房间）；④ 美术升级：菱形绒布暗纹+双层金框背景、带双环/格纹/水印的牌桌、头像+庄/机/托标记+抓分+倒计时徽章的四家座位牌、金色胶囊倒计时、金/绿渐变胶囊按钮、选中牌上浮金边、结算页限宽居中；⑤ 登录入口页去掉测试服按钮、服务器地址、证书指纹与 wss 说明，只留品牌徽章+昵称+「进入游戏」，默认服务器内置；大厅也隐藏 wss 地址。已在 BlueStacks 0.6.8 横竖屏实测（`docs/screens/v068/`）。APK `dist/datong-huolong-0.6.8-release.apk`（versionCode 16，9,959,658 字节，SHA256 `FE63B2C976D637CFF8E649D0D65AAA185C0DF04D142EB63A85C3707263052E52`）；服务端未改仍为 `0.6.5`。
> ⑫ **0.6.9（2026-12-16）手机横屏紧凑布局 + 手动托管 + 竖屏美化 + 语音播报**：学习同城游攉龙与欢乐斗地主——① 手机短横屏（高 < 500dp）专用紧凑牌桌 TableCompact：顶栏 28dp 一行，对家顶部胶囊、左右竖牌座位、自己左下横牌、中央两行状态+倒计时+桌面分、四家出牌朝中央、蓝色「大」角标；底部紧凑托盘 = 单行操作条 + 固定 116dp 手牌区，手牌 36×49dp、单行最多 20 张不叠压（19 张铺满整宽），两行时下行约 58% 学同城游（24 张 14+10、39 张 20+19）；② 手动托管：顶栏「托管/取消托管」金底高亮 + 菜单入口，托管中手牌变灰并覆盖金色大字「点击取消托管」遮罩，点击即取消，服务端自动出牌；③ 登录入口短横屏改左右双栏，首屏无需滚动即可进游戏，无任何登录链接；④ 更多菜单改自绘 3×3 宫格，411dp 高完整可见；快捷语面板 2×4 方言词条可发气泡；规则/看分/上轮/看底/设置改自绘限高滚动弹窗；⑤ 竖屏美化：大座位头像 48dp，中央状态卡拉宽 + 闲家分进度条 + 桌面分 + 上墩回顾，自己改横向铭牌，最近日志居中胶囊，手牌托盘金边卡片，侧位出牌不再压中央卡；⑥ 语音播报：阶段播报、轮到你出牌、快捷语念白、拿下有分墩「好牌/大你」、相对方位「只剩 X 张牌了」、托管开关提示；⑦ 修复机器人头像重复「机」角标。已在 BlueStacks 1080×2400@420 手机比例横竖屏实测（`docs/screens/v069/`）。APK `dist/datong-huolong-0.6.9-release.apk`（versionCode 17，10,025,194 字节，SHA256 `A4DC0714203374DBA36E9E1A79700A8C573487BBD64B871067890197901DE202`）；服务端未改仍为 `0.6.5`。
> ⑬ **0.7.0（2026-12-16）参考市面棋牌补齐记牌器 + 真实音效与背景音乐 + 出牌动效**：① **记牌器**（学同城游/欢乐斗地主/JJ）：更多菜单新增入口，弹窗汇总「未露面 / 未见分牌（分+张数）/ 已露面」+ 关键大牌「大王·小王·级牌·2」+ 级牌/2/A→3 × ♠♥♦♣ 14 行网格（主花色列金框高亮、5/10/K 金底分牌、0 张灰显），口径 = 162 − 手牌 − 本局已出牌 − 已公开底牌（底牌未公开含 6 张并注明），纯本地统计不参与判定；服务端 `game.sync` 新增 `playedCards`（本局四家全部已出的牌），重连后记牌器仍准确；② **真实音效**：`ui/SoundManager.kt`（SoundPool）选牌/发牌/出牌/得分/胜利/失败 6 条合成 WAV（`scripts/gen-audio.py` 生成）；③ **背景音乐**：MediaPlayer 循环 24s 古筝风拨弦循环曲 `bgm_table.wav`，连接成功后随「背景音乐」开关启停、后台暂停前台续播；④ **动效**：四家出牌 0.72→1.0 缩放淡入 190ms、中央与紧凑布局桌面分 1.5x→1.0 弹簧脉冲。服务端 `datong-huolong-server:0.7.0` 已部署（91 单测全过），Android 29 单测全过，BlueStacks 实测记牌器横竖屏/重连还原/音频播放器与音效触发（`docs/screens/v070/`）。APK `dist/datong-huolong-0.7.0-release.apk`（versionCode 18，11,313,698 字节，SHA256 `8BE27053AF323188F26710A3DCD6EB9A1A283644230D8A54EEC89AB219696A3C`）。
> ⑭ **0.8.0（2026-12-16）发牌途中亮主可玩 + 竖版紧凑状态卡 + 30 秒出牌 + 界面再美化 + 结算「准备」续局**：① **发牌途中亮主**：服务端 `DEAL_WINDOW_RATIO` 0.7→0.6（约 9s 发完 39 张，窗口 15s），新增 `botDeclareNow(force)` / `scheduleBotDeclareThink`——机器人/托管位在发牌批次到达后思考 900ms，手里大王数严格多于当前最高就立刻亮主/反主（一次亮出全部大王，选大王最多的座位），真人非托管手里有能亮的大王时不抢，发完牌 400ms 兜底；客户端 DECLARE 阶段按边发边长的当前手牌实时判断「亮主/反主」按钮，发牌途中亮主日志不被后续进度覆盖；② **竖版中央状态卡缩小**：`SlimCenterStatus`（宽 104–172dp、约 48dp 高，标题+倒计时同行，副行墩数/桌面分/闲家分或「发牌中 n/39」），竖屏与矮桌横屏（maxHeight<520dp）统一使用，不再挡住对家/上下家出的牌（对家出牌区竖屏 128dp、矮横屏 78/104dp）；③ **出牌倒计时 60s→30s**：`rules.config.json timers.turnMs` 60000→30000、`DEFAULT_TURN_MS=30_000`，客户端倒计时显示上限钳到 30；④ **界面美化**：绒布径向聚光 + 斜向缎面高光 + 暗角 + 菱形格暗纹、中央回纹双环 + 12 枚菱形钉刻度、内框金线 + 四角回纹压角 + 居中水印、手牌 Dock 顶部金色高光条、对家剩牌改为迷你牌背+张数（1–5 张橙色预警）、竖屏自己座位改横向铭牌；⑤ **第二局后不开第三局修复**：移除结算后 6 秒定时器自动续局（真人离线/未点导致 24 次重试后 `abortRound('no_human_online')` 回 WAITING），SETTLING 静置等待、5 分钟无人准备才 `abortRound('ready_timeout')`；⑥ **结算页「准 备」按键 + 4 家全准备续局**：`SettlementReadyBlock`（4 家准备状态 chip + 金色「准 备」→「已准备 · 等待其他玩家（n/4）」），服务端 `room.ready` 在 SETTLING 只接受 true，四家全准备且至少一名真人玩家在线 → `startNextRound` 立即开下一局并清零准备态，`nextRound` 等价点准备，机器人始终自动准备，重连 `markConnected → maybeStartFromReady`；另修 `requireNoRoom` 在房间解散后清理连接 seat 绑定。服务端 `datong-huolong-server:0.8.0` 已部署（93 单测全过），Android 29 单测全过，BlueStacks 实测发牌途中机器人亮主、横竖屏紧凑状态卡、30s 倒计时、结算准备按钮、第 2 局后点准备开第 3 局（`docs/screens/v080/`）。APK `dist/datong-huolong-0.8.0-release.apk`（versionCode 19，11,330,082 字节，SHA256 `DDD714815C5C662BF34B42D78F7CDD8F16E2E2A847B7D9723D64BEDC708A7116`）。
> ⑮ **0.9.0（2026-12-16）「轮到你出牌」移出中央 + 语音降频 + 出牌语音 + 双口音男女声四套语音包 + 牌桌布局再优化**（仅 Android 客户端，服务端仍 0.8.0 未动）：① 中央状态条（SlimCenterStatus / CompactCenterStatus / CenterStatus）出牌中只显示「第 N 墩 + 倒计时」与「桌面分 · 闲家 x/120」，不再出现轮次文字；改在底部手牌托盘操作条左端显示金色呼吸胶囊 `TurnBadge`（「轮到你出牌」+ 倒计时，紧凑布局为「该你出牌」，≤5 秒变红），同时自己回合时托盘金边呼吸高亮、「出牌」按钮金色光晕呼吸放大；未轮到只显示「等待 XXX 出牌…（剩 Ns）」。② 语音降频：删掉每墩得分播报、托管开关播报、结算长句、轮到时逐条念跟牌张数；只保留亮主/埋底/扣王/开始出牌/轮到你出牌（每回合一次）/大牌出牌/杀·溜/剩一两张/赢了·输了。③ 新增出牌语音 `announceKey`（单测 12 条）：单张大王/小王→「出大王/出小王」；对 2/对大王/对小王→「对二/对大王/对小王」；三张→「流星三…流星十、流星钩/圈/凯/尖、流星二、流星大王」；非主牌花色首出后跟牌：全用主牌→「杀了」，断门未杀改垫副牌→「溜了」，跟住/主牌首出不喊。④ 四套内置语音包 `assets/voice/{cm,cf,dm,df}/*.wav`（普通话/大同话 × 男声/女声，各 31 条 16kHz 单声道，共 124 条约 3.7MB），`scripts/gen-voice.ps1` + `voice-lines.json` + `trim-voice.py` 可一键重生成、真人录音同名覆盖即可替换；`VoiceSpeaker` 用 SoundPool 低延迟播放、新播报打断旧播报，快捷语仍走系统 TTS；设置弹窗新增「语音口音：普通话/大同话」「播报音色：男声/女声」单选胶囊，点选立即切换并试听，存 `Prefs.voiceLang/voiceGender`（旧 `dialectEnabled` 迁移）。⑤ 牌桌布局参考欢乐斗地主收敛：中央极简、四家出的牌贴头像区、底部托盘（信息行 + 操作条 + 手牌区）成为唯一视觉焦点。Android 单测 41/41 通过，BlueStacks 横/竖屏/窄屏（360dp）实测（`docs/screens/v090/`）。APK `dist/datong-huolong-0.9.0-release.apk`（versionCode 20，12,250,606 字节，SHA256 `E3179358AFECBA2730B45E453A2F09CA408E462046A1839EEBF277229B988B84`）。
> ⑯ **0.10.0（2026-12-17）试玩 QQ 攉龙学节奏：一墩出完「墩停留」+ 赢家「+X分」金标 + 牌桌「上一轮」一键复盘**（仅 Android 客户端，服务端仍 0.8.0 未动）：用 Freefall 操作本机桌面 QQ 游戏「攉龙」实测（见 `docs/QQ攉龙试玩观察-20261217.md`），学到 QQ 攉龙四家出完一墩后牌会在桌上停留约 2 秒再清桌、赢家「大」标保留、右下角有「上一轮」快捷入口等；据此新增 `ui/TablePacing.kt`（`TRICK_LINGER_MS=1500ms` + 纯函数 `displayTrick / isLingering / displayLeader / lingerBonusPoints / lingerWinnerSeat / deskPointsTrick`），`GameTableScreen` 在 `state.lastTrick.trickIndex` 变化且 PLAYING 时置 `lingerOn` 1.5 秒：停留期 `state.trick` 为空时四家出牌区继续显示上一墩 `lastTrickPlays`，保留赢家「大」角标并在赢家牌面挂「+X分」金标（没分不挂）、中央/紧凑状态条的桌面分继续显示上一墩的分；下一墩第一手一出立刻让位；`TrickRow` 入场动效改按（座位+牌面）重放避免切停留瞬间重弹；`TableBox` 与 `CompactTableBox` 右下角新增「↺ 上一轮」小胶囊（PLAYING 且 `lastTrickPlays` 非空时显示，一键打开「上一墩复盘」）；`TablePacingTest` 10 条单测。Android 单测 51/51 通过，BlueStacks 横/竖屏逐帧实测（`docs/screens/v100/`）。APK `dist/datong-huolong-0.10.0-release.apk`（versionCode 21，12,250,602 字节，SHA256 `A92B3548D644E76BDD5E9AEA1387F18650DA5358E3AAA5DDCEB934157B73AFB5`）。
> ⑰ **0.11.0（2026-12-17）扑克牌分布、牌面样式与页面占比优化**（仅 Android 客户端，服务端仍 0.8.0 未动）：针对 v100 截图手牌固定 44/48dp 造成「少牌浮中间、多牌留大片空白、托盘写死高度空黑框、出牌卡 28dp 偏小」等问题——① 新增 `ui/HandLayout.kt`（`HAND_CARD_ASPECT=1.42f`，纯函数 `handLayout(availWidth,count,minCardW,maxCardW,gap,maxGap,aspect)`）：按最小牌宽算单行容量，放得下就单行放大均分铺满（竖屏少牌放大到 60dp），放不下拆两行各自居中，两行能放下就加宽到 max 并把余量摊到间距（横屏 56dp+≤14dp 间距），实在放不下才保持 min 牌宽叠压并切紧凑角标牌（步进 < 牌宽×0.86 才 dense）；② `HandGrid`/`CompactHandGrid` 改用 handLayout（横屏 min46/max56/gap6/maxGap14；竖屏 min46/max60/gap6/maxGap12；紧凑 min34/max38/gap3/maxGap10），`HandDock`/`CompactHandDock` 去掉写死的 82/116/152/164dp 高度改随牌高自适应；③ `TrickRow` 新增 `cardW` 参数按牌宽等比缩放「大/+分」徽标，≥4 张自动叠压 30%；`TableBox` 竖屏大牌桌出牌牌宽 28→38dp（紧凑 26dp、普通 32dp），四家出牌位置重排——上下家出牌卡不再压座位牌底角、对家出牌区避开「抓N」胶囊、自己出牌区加高；④ `CardViews.kt` 牌面整体重绘：纯白纸面 + 正红/墨黑，左上大点数花色、非紧凑居中大花色 + 右下 180° 倒置「点数+花色」角标 + 顶部高光、主牌右上金色「主」胶囊（紧凑为左下金条）、王卡红（大王）/墨青（小王）双色 + JOKER + ★、选中上浮 9dp + 金色外发光 + 金边 + 底部金条，所有字号间距按牌宽等比缩放；`MiniCardFace` 支持任意宽度缩放，`DisplayCardFace` 同步调色板；⑤ 托管提示从盖在手牌正中的胶囊挪到操作条（「托管中，自动出牌…」+ 金色「取消托管」按钮），手牌只压暗不盖字、点牌面仍可取消；⑥ 版本号 versionCode 22 / versionName 0.11.0 / `CLIENT_VERSION=android-0.11.0`。新增 `HandLayoutTest` 11 条，Android 单测 62/62 通过；BlueStacks 横竖屏实测（`docs/screens/v110/`）。APK `dist/datong-huolong-0.11.0-release.apk`（versionCode 22，12,266,986 字节，SHA256 `40F6721911F83DE77CC8EFEBAB9CA5E61E6DF7308127CEE8F996AD3A96A01A83`）。
> ⑱ **0.12.0（2026-12-17）试玩桌面欢乐斗地主学美术：金色 3D 小闹钟 + 晋北黄昏场景桌 + 顶栏记牌条 + 庄/闲折角缎带 + 金/蓝立体按钮 + 渐变结算大字**（仅 Android 客户端，服务端仍 0.8.0 未动）：用 Freefall 操作本机「欢乐斗地主 8.059.106.19219」连打 3 局（胜/负/胜），观察文档 `docs/欢乐斗地主试玩观察-20261217.md` + 8 张参考截图 `docs/screens/ddz-reference/`；据此新增 `ui/TableSkin.kt`（`GoldAlarmClock` 金/红渐变表盘 + 双铃提手底脚 Canvas 小闹钟，≤5s 变红；`DrawScope.drawJinbeiDusk` 牌桌上沿暖霞 + 落日 + 远山 + 城墙垛口/重檐城楼/六层雁塔剪影；`counterCells` 纯函数 + `CounterStrip` 半透明记牌条，16 格 大王/小王/级/2/A/K/Q/J/10/9/8/7/6/5/4/3，0 灰显）；`GameTableScreen`/`TableCompact`：记牌条贴牌桌左上角（竖屏 <600dp 自动 8+8 两行避让对家，横屏单行，点击开完整记牌器），所有倒计时胶囊/闹钟位（SlimCenterStatus、CenterStatus、SeatTile 头像角、CompactCenterStatus、CompactSeatPill/Side）统一换小闹钟；`TrickRow` 新增 `identity` 右上角折角缎带（庄橙金 / 闲天蓝，四家出牌按 dealerSeat 自动传入），「大」标固定移到左上、+X分 固定左下；`PillButton` 新增 `Blue` 类（提示/清除改天蓝，Gold 四段渐变），全部胶囊加顶部高光条 + 底部暗线；`SettlementPanel` 头部改「我方胜/对方胜」26sp 衬线渐变烫金/红金大字；版本号 versionCode 23 / versionName 0.12.0 / `CLIENT_VERSION=android-0.12.0`。新增 `CounterStripTest` 3 条，Android 单测 65/65 通过；BlueStacks 横竖屏实测（`docs/screens/v120/`）。APK `dist/datong-huolong-0.12.0-release.apk`（versionCode 23，12,266,986 字节，SHA256 `206B7D1F2479CDE9E831902C05D70C04303D39A5147F613AAD4BDD620D8ABB78`）。
> ㉑ **0.15.0（2026-12-17）「云中四景」大同文旅扑克牌重设计 + 轮次牌移左上角并全量改「轮」+ 出牌区三类标签全部外挂不压牌**（仅 Android 客户端，服务端仍 0.8.0 未动；用户反馈「中间那个第几墩显示不好看」与「扑克牌图案不够美观还有重叠」，参考 `doubao-creative-design` 规范）：① **扑克牌「云中四景」**（`ui/DatongArt.kt` 重写 + `ui/CardViews.kt` 版式重排，纯 Compose Canvas 矢量、不增位图，54 张一致、任意尺寸清晰）：♠ 云冈石窟（墨青 `#1C463F/#3C7A6E/#E4F1EC`）、♥ 悬空寺（朱砂 `#B0352C/#D56A50/#FBE7DE`）、♦ 九龙壁（琥珀 `#A65E18/#D3963E/#FBEBCF`）、♣ 大同古城（松绿 `#26593F/#4C8A64/#E4F0E5`）；大王=云冈大佛（朱红漆底金身）、小王=悬空寺（墨青漆底）；手牌版式=左上大点数+花色、右上「主」金标、中央拱形画窗（双金/银环+淡彩底+重绘地标插画：云冈大佛剪影、悬空寺双模式、深琥珀亮金龙九龙壁、古城墙雁塔）、底部居中名章「云冈/悬空/九龙/古城」+ 菱形金饰；王卡「云冈石窟/悬空寺」名章从标题列移到画窗下方居中（不再压画窗金/白环、不再被右缘裁切），标题列只留 JOKER + 大王/小王；② **轮次牌与文案**：`RoundPlaque` 移出牌桌中央，出牌阶段改为左上角（记牌条下方）金边小牌「第 N 轮 + 小闹钟 / 桌面分 · 闲家 x/120 / 上轮 xxx 拿下 +N」，牌桌正中留给四家出的牌；全量「墩」改「轮」：`data/GameStore.kt` 中央日志「第 N 轮 xxx 拿下（+N 分，对方）」、`GameTableScreen.kt` / `ui/TableCompact.kt` 轮次牌与上轮行、`ui/RulesDialog.kt`「最后一轮」、结算「闲家赢下最后一轮 / 庄家方赢下最后一轮」；③ **出牌区标签外挂**（`TrickRow`）：「大」蓝标挂牌左外沿（x=-(8.6s+9)dp）、「庄/闲」身份小标挂牌右外沿（只压牌边 1.6dp）、赢家「+N分」金标挂牌底外沿（不再分别压住左上点数、右上画窗、画窗下缘）；≥4 张叠压 0.26；④ 版本号 versionCode 25→26 / versionName 0.14.0→0.15.0，`net/Protocol.kt` `CLIENT_VERSION=android-0.15.0`。单测 80/80（10 个测试类，0 失败）；Androidbox Main（Android 16，1920×1080@240 全屏）房 65YBY9 实测 3 局：发牌 9/39、亮主扣王 39 张两行含大小王（名章居中不裁切）、无人托管 33 张两行满幅（截图 03）、四家出牌「大/庄/闲」外挂、第 13 轮停留期右侧 Q♥ 牌底「+15分」金标（截图 04+细节 09）、第 15 轮左侧 Q♣ 牌底「+5分」（截图 05）、中央日志「第 9 轮 机器人2 拿下」「第 12 轮 机器人1 拿下（+15 分，对方）」「第 14 轮 机器人3 拿下（+5 分，对方）」、两局结算「闲家赢下最后一轮」「庄家方赢下最后一轮」+ 底牌 6 张新牌面（截图 06/07）；截图 `docs/screens/v150/`（9 张 + report.json）。备注：测试中途模拟器被同机并发进程反复拉起系统语言设置页，竖屏/440dpi 紧凑横屏未在最终包重拍（共用组件，0.14 同版式已验）；重连落在 SETTLING 阶段偶现「结算中…」空表为既有边界问题，非 0.15 引入未改。APK `dist/datong-huolong-0.15.0-release.apk`（versionCode 26，16,104,638 字节，SHA256 `3905AEBD5809EA2FA63F606DD3FF1C4BB4AFCD8215AF9B1FD7AE20691877ABF1`，签名证书 SHA-256 `0affe200…afbe638444` 同旧版）。
> ⑳ **0.14.0（2026-12-17）地标牌面去重复 + 等待房精简一屏 + 「轮到你」每局一次 + 出牌报牌全量（+104 条语音）+ 横竖屏一体化大牌紧凑**（仅 Android 客户端，服务端仍 0.8.0 未动）：① **牌面**：0.13 把地标放在中央 α=0.12 暗纹层又被 26sp 大花色压住导致「新旧图案重复、新图案没画出来」；重写 `CardViews.kt`——非紧凑手牌删中央大花色与右下倒置索引只留左上角点+花色，`DatongArt` 地标线描改牌面主体（0.72×0.56、x+2.2s/y+3.2s、墨 0.86 + 淡墨月轮底/金线细环），底部保留「云冈/悬空/九龙/古城」小印章，大王=云冈大佛上半 JOKER+名称下半烫金剪影，小王=悬空寺；`MiniCardFace`/`DisplayCardFace` 同步；② **等待房间页重写**（`RoomScreen.kt`）：删 S0/S1 座位号、9 行对局信息合并一行、删系统公告列表；顶部房间码+「点房间码可复制」（保留 6 位随机码，好友加入要填），2×2 紧凑座位卡（头像/昵称/房主/我方上家对家下家/状态/移出），操作区 [准备|邀请好友]、[机器人补位(N)|开始对局/等待全部准备] + 一行状态 + 解散房间，横屏分栏竖屏单栏一页放下；新增 `humanLogText(text, room)` 去掉日志/结算里残留 `P1(S0)` 改昵称+方位；③ **语音频次与报牌**：新增 `ui/TurnVoiceGate.kt`（每局第一次轮到自己播一次，之后仅连续 3 个超时/托管回合再提醒，手动出牌清零），替换原每回合都念；`announceKey` 全量：杀/溜优先（红桃主杀→杀、没杀→溜），单张 13 档（大王/小王/单2/单尖/单K…单3）、对子 12 档（对王/对2/对尖…对3）、三张沿用流星三张等、混合跟牌报「跟上」；`VoiceKeys` 增 FOLLOW+SINGLES 13+PAIRS 12 共 57 键，`scripts/voice-lines.json` 与 `assets/voice/{cm,cf,dm,df}` 各补 26 条共 104 个 WAV（dm/df `text_to_audio_plus` 晋语大包片大同口音，cm/cf SAPI；`trim-voice.py` 16k 单声道）；设置说明更新；④ **布局**：`HandLayout.kt` 加 `fanOverlap`（横 0.07/竖 0.10 微叠换取更大牌宽），dense 阈值 0.86→0.80（37 张竖屏保留全牌面）；横屏手牌 50~66dp、竖屏 46~64dp、行距 0；横竖屏非结算期都铺全屏 `TableBackdrop`、`TableBox/HandDock` 全程 seamless 不再有独立托盘框；出牌区 `TrickRow` 放大（横屏 44dp/紧凑横屏 30dp/竖屏 30dp）；`TableCompact` 对家出牌 top 36/38dp、中央状态下移 8dp 避开角标；⑤ 版本号 versionCode 25 / versionName 0.14.0 / `CLIENT_VERSION=android-0.14.0`。单测 80/80（`AnnounceTest` 16 条重写、`TurnVoiceGateTest` 4、`HandLayoutTest` +3、`VoicePackAssetsTest` 57 键）；BlueStacks 实测等待房、33 张新牌面、出牌 8♣ 拿墩日志「第 7 墩 P1 拿下」、竖屏无缝、440dpi 紧凑横屏（`docs/screens/v140/`）。APK `dist/datong-huolong-0.14.0-release.apk`（versionCode 25，16,088,254 字节，SHA256 `10F44C63DF1469BE253A8643791BB86C42DF16B12AF4B2B24F056084C109B938`）。
> ⑲ **0.13.0（2026-12-17）修「提示」挤出「出牌」+ 横屏去框一体化 + 扑克牌大同文旅重制 + 大同话语音重录**（仅 Android 客户端，服务端仍 0.8.0 未动）：① **按钮撑满修复**：0.12.0 给 `PillButton` 加的高光/暗线放在 wrap-content Box 里用 `fillMaxWidth(0.78f/0.72f)` 把每个胶囊撑满整行剩余宽度（「提示」被拉长把「清除/出牌」挤出屏幕），改为包在 `Box(Modifier.matchParentSize())` 内按比例定位，胶囊恢复按内容收窄；`ActionBar` 改 `BoxWithConstraints`，竖屏窄屏（`maxWidth < 440dp` 且非紧凑）轮到自己出牌时拆两行：第一行 `TurnBadge(compact)` + 状态/提示文案（weight 1、单行省略），第二行右对齐 `[清除 62×36 / 提示 76×38 天蓝 / 出牌 104×42 金]`，横屏保持单行；② **横屏无缝一体化（学欢乐斗地主）**：`ui/TableSkin.kt` 新增 `TableBackdrop(modifier, compact)`（全屏 Canvas：绒布径向聚光 + 缎面高光 + 暗角 + `drawJinbeiDusk(bandFraction=0.15/0.16)` 晋北黄昏天际线 + 菱格暗纹 + 中央回纹双环/刻度 + 整屏金线内框/四角回纹），`drawJinbeiDusk` 加可选 `bandFraction`；`GameTableScreen` 外层改 `Box` 铺 `TableBackdrop`，`TableBox/CompactTableBox` 加 `transparent`、`HandDock/CompactHandDock` 加 `seamless`、`HandGrid` 加 `denseRows`、`ActionBar` 加 `slim`、`CompactHandGrid` 紧凑行——手牌（39 张两行 19+20、21 张单行居中）、操作条、信息行直接浮在牌桌背景上不再单独成框；竖屏保留原托盘，结算态不变；③ **扑克牌大同文旅重制**：新建 `ui/DatongArt.kt`（`DatongLandmark`：♠云冈石窟「云冈」/♥悬空寺「悬空」/♦九龙壁「九龙」/♣大同古城「古城」；`drawDatongLandmark` 纯矢量画佛龛大佛/悬空楼阁/九龙壁蟠龙/古城墙雁塔）；`CardViews.kt` 非紧凑手牌加内圈细金框 + 中央地标暗纹 + 底部小印章，大王/小王改烫金地标剪影（云冈大佛/悬空寺）并标「云冈大佛」「悬空寺」，Mini/Display 同步加暗纹；④ **大同话语音重录**：旧版是 Windows SAPI 普通话语音读带「咧/啥」文案被听成陕西腔；重写 `scripts/voice-lines.json` d 列文案（避开「咧/啥」，改「啦/嘞/哇」「撂、咱、俩」等大同语气），按「晋语大包片大同城里口音、晋北腔、短促入声，不要普通话播音腔/陕西关中口音」用 `text_to_audio_plus` 逐条生成 dm（男中年粗厚豪爽）/df（中年女声亮堂爽利）各 31 条，经 `scripts/trim-voice.py` 转 16k 单声道 16bit 写入 `assets/voice/dm|df`（cm/cf 未动）；`VoiceCoach.dialectize()` 同步改文案，设置弹窗说明改为「0.13.0 按晋语大包片大同口音重录」并精简两行显示，口音（普通话/大同话）× 音色（男声/女声）四套自由组合；⑤ 版本号 versionCode 24 / versionName 0.13.0 / `CLIENT_VERSION=android-0.13.0`。新增 `VoicePackAssetsTest` 3 条，Android 单测 68/68 通过；BlueStacks 实测横屏无缝牌桌、39/21 张手牌、411dp 窄屏两行操作条「提示/出牌」完整可见、结算准备续第 4 局、设置弹窗（`docs/screens/v130/`）。APK `dist/datong-huolong-0.13.0-release.apk`（versionCode 24，13,255,542 字节，SHA256 `B37E460664707EA683AF6DEA16A81BED833E22BE9B85C6ADC866149DF1C9B332`）。
> ⑨ **0.6.6（2026-12-16）补齐最后 4 项 P0/P1**：① 手牌两行全显（39 张按两行均分、负间距叠放，一次全在屏内，无需滚动）；② 本地战绩（SharedPreferences 最多 50 条：时间/胜负/闲家墩分/最终分/升级，重连同局不重复计数，大厅「战绩」可看可清空）；③ 主题桌布解锁（墨绿绒布默认、晋北黄土地 1 局、长城夜色 5 局、杏花红帐 10 局，大厅「主题」切换，全局背景生效）；④ 纯人声大同方言语音包：`res/raw/voice_*.wav` 7 条内置人声（轮到你/埋底/庄家埋底/扣王/出牌/赢/输），方言语音开启时优先 MediaPlayer 播放，不依赖系统 TTS。APK `dist/datong-huolong-0.6.6-release.apk`（versionCode 14，9,959,654 字节，SHA256 `D1F609BFE8B6C505F553A6BEB903F1E193E91A5D2A2EC9A289422A80B48156DA`）；服务端未改仍为 `0.6.5`。
> ⑦ **0.6.4（2026-12-16）采纳同城游攉龙「栽王/截王」规则**：① 栽王 = 用手上大王换底牌中同张数的**非分牌**（5/10/K 不得退还，按从小到大退）；② 只要有人栽王（庄家埋底含大王或任意玩家扣王），底牌立即对**所有人可见**，牌桌顶栏「看底」可随时查看；③ 借鉴同城游 P0 体验：顶栏「看分/上轮/看底」、四家座位旁「抓N」累计抓分、当前出牌人头像旁倒计时、结算强化与规则页补充。服务端已升 `datong-huolong-server:0.6.4` 部署到腾讯云，APK 为 `dist/datong-huolong-0.6.4-release.apk`。
>
> 本文覆盖：§1 从零部署（含实例领取/镜像/安全组/SSH 密钥/Docker/日志/重启策略/备份）→ §2 证书与指纹 → §3 备份与恢复 →
> §4 迁移 Runbook → §5 运维速查 → §6 APK 打包与签名 → §7 阶段验收对照 → **§8 内测检查清单** → **§9 常见问题排查** →
> **§10 免费服务器到期迁移步骤** → **§11 分发与合规声明** → **§12 附录：完整 Gradle 配置**。

---

## 0. 选一台免费/试用云服务器

| 方案 | 配置 | 适合 | 注意 |
|---|---|---|---|
| 阿里云 / 腾讯云 轻量应用服务器（新人试用 / 学生机） | 2 核 2G，Ubuntu 22.04/24.04 | **首选**，x86_64，Docker 文档齐全 | 试用期 1~3 个月，到期前按 §10（详细 Runbook §4）迁走 |
| 腾讯云 / 阿里云 ECS 试用（按量/包月试用） | 1 核 2G（最低 1 核 1G 也能跑，compose 已限 512MB） | 同上 | 带宽 1~3Mbps 足够（四人打牌流量极小） |
| Oracle Cloud Always Free（ARM Ampere A1） | 最高 4 核 24G（免费额度内选 1~2 OCPU 即可） | 想长期免费用 | 选 **Ubuntu 22.04 ARM64** 镜像；`better-sqlite3` 有 linux-arm64 预编译包，`docker compose up -d --build` 直接可编；开机后要在安全列表放行端口（Oracle 有两层：子网 Security List + 实例内 iptables） |

通用要求：

- 系统：Ubuntu 22.04 / 24.04 LTS（Debian 12 也可）。
- 公网 IPv4 一个（免费机通常是动态/固定公网 IP；**IP 变了要重签证书**，见 §2.4）。
- 不需要买域名、不需要备案、不占用 80/443。

---

## 1. 从空机到可玩（阿里云/腾讯云试用机，一条线）

### 1.0 购买/领取免费实例 → 选 Linux 镜像 → SSH 密钥登录

1. **领取实例**（以阿里云/腾讯云为例，二选一）：
   - 阿里云：控制台搜「免费试用」/「轻量应用服务器」→ 领 2 核 2G 试用（或学生机）→ 地域选离你近的（如华北/华东）。
   - 腾讯云：控制台搜「轻量应用服务器」→ 新人/试用活动 → 2 核 2G；或 Oracle Cloud 免费套餐选 Ampere A1（ARM）。
   - 记下控制台给的 **公网 IPv4**（例：`1.2.3.4`，下文 `<IP>` 均指它）。
2. **选择 Linux 镜像**：系统镜像选 **Ubuntu 22.04 LTS**（或 24.04 LTS），x86_64（Oracle ARM 选对应 aarch64 镜像）；**不要选**带宝塔/预装网站面板的镜像，不要开 Web 服务。
3. **SSH 密钥登录**（推荐，不靠密码）：
   - 本机生成密钥（已有 `~/.ssh/id_ed25519.pub` 可跳过）：
     ```powershell
     ssh-keygen -t ed25519 -C "huolong-ops"
     Get-Content "$env:USERPROFILE\.ssh\id_ed25519.pub"
     ```
   - 云控制台创建实例时选「密钥对」→ 导入刚生成的公钥（或选「创建后绑定密钥对」→ 绑定实例 → 按提示**重启一次**生效）。
   - 登录：`ssh -i "$env:USERPROFILE\.ssh\id_ed25519" ubuntu@<IP>`（腾讯云 Ubuntu 默认用户名是 `ubuntu`，阿里云可能是 `root` 或 `ecs-user`，以控制台为准）。
   - 可选加固：`sudo sed -i 's/^#\?PasswordAuthentication.*/PasswordAuthentication no/' /etc/ssh/sshd_config && sudo systemctl reload ssh`。

### 1.1 安全组 / 防火墙（先做，只开两个口：SSH 22 + 业务 8080）

云控制台 → 该实例的「安全组 / 防火墙」入方向规则：

| 方向 | 协议 | 端口 | 来源 | 用途 |
|---|---|---|---|---|
| 入站 | TCP | 22 | 你的宽带 IP（能限定就限定） | SSH 管理（密钥登录） |
| 入站 | TCP | **8080** | 0.0.0.0/0 | 业务端口（唯一对外端口：https + wss 共用） |
| 入站 | 其他 | 全部拒绝 | — | **不开 80 / 443 / 其他端口** |
| 出站 | 全部 | 全部允许 | — | 仅系统更新与拉镜像用 |

- **不要**开 80/443：没有域名、不备案、不提供公开网页；本项目刻意不用 443 端口。
- 8080 是唯一业务端口：配了 TLS（默认）就是 `https + wss` 加密入口；**不要**把服务端切成明文再给 release 包用（明文仅限 debug 包内网调试，见 §9「ws 明文被拒」）。
- 云机本机防火墙（如启用了 ufw）也要放行：`sudo ufw allow 22/tcp && sudo ufw allow 8080/tcp && sudo ufw enable`（Oracle 走实例内 iptables，见 §9）。

### 1.2 装 Docker（SSH 上机后）

```bash
# Ubuntu 22.04/24.04
sudo apt-get update
sudo apt-get install -y ca-certificates curl openssl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker "$USER" && newgrp docker
docker compose version        # 需要 v2 插件（get.docker.com 自带）
```

> **国内机实测补充（腾讯云轻量 2026-12-16 实测，详见 `docs/06-腾讯云轻量部署记录.md`）**：`get.docker.com` / `download.docker.com` / `registry-1.docker.io` 均直连不通。改用 Ubuntu 官方源 + 腾讯云内网 Docker Hub 镜像：
> ```bash
> sudo apt-get install -y docker.io docker-compose-v2     # 得 docker 29.x + compose v2.40.x
> sudo usermod -aG docker "$USER"
> sudo tee /etc/docker/daemon.json <<'EOF'
> { "registry-mirrors": ["https://mirror.ccs.tencentyun.com"] }
> EOF
> sudo systemctl daemon-reload && sudo systemctl enable --now docker && sudo systemctl restart docker
> ```
> 另外 `better-sqlite3` 的 `prebuild-install` 从 GitHub Releases 下载会超时，仓库里的 `server/Dockerfile` 已内置 `ENV npm_config_better_sqlite3_binary_host=https://registry.npmmirror.com/-/binary/better-sqlite3`，无需再改。

### 1.3 上传代码（只传 `server/` 就够跑，推荐连 `scripts/` 一起传备用）

在**本机**（Windows PowerShell，仓库根目录）用 scp 传（云机 IP 记为 `<IP>`）：

```powershell
scp -r server scripts ubuntu@<IP>:~/huolong/
# 云机上精简掉不需要进镜像的东西（可选）：
#   rm -rf ~/huolong/server/node_modules ~/huolong/server/dist ~/huolong/server/data
# 注意：server/.env 不要从开发机带上去，云机上用 .env.example 重新生成
```

> 也可以 `git`/压缩包上传；只要保证云机上 `~/huolong/server/` 里有
> `src/ config/ package.json tsconfig.json Dockerfile docker-compose.yml .env.example`（以及 `scripts/` 供备份用）。
> `server/` 目录里如果带了本机调试残留（`data/`、`backups/`、`certs/`、`.env`），上传前删掉更干净。

### 1.4 生成自签证书（在云机上，仓库根目录 `~/huolong/`）

**方式 A（云机自带 openssl，推荐）**：

```bash
cd ~/huolong
./scripts/gen-cert.sh --out server/certs \
  --san IP:<公网IP>,IP:127.0.0.1,DNS:localhost \
  --days 3650
cat server/certs/pin.txt
```

**方式 B（没有 openssl，用 Node 等价工具）**：需要先在 `server/` 里 `npm ci && npm run build` 产出 `dist/tools/selfcert.js`：

```bash
cd ~/huolong
node server/dist/tools/selfcert.js --out server/certs \
  --san IP:<公网IP>,IP:127.0.0.1,DNS:localhost --days 3650 --cn datong-huolong
```

两种方式产物完全一致，`server/certs/` 下得到 3 个文件：

| 文件 | 说明 |
|---|---|
| `server.crt` | 自签 X.509（ECDSA P-256，CN=datong-huolong，SAN 必须含你填的 IP） |
| `server.key` | 私钥（**权限 600，不外传、不进版本库**） |
| `pin.txt` | `sha256/<base64>`，就是 App「证书指纹」栏要填的那一串 |

> **SAN 里必须写公网 IP**：App 连 `wss://<IP>:8080` 时主机名校验照常生效（pin 只固定公钥，不代替主机名校验）。
> 换 IP / 换证书后指纹就变了，要重新把 `pin.txt` 发给所有玩家。
> 开发机模拟器访问宿主机是 `10.0.2.2`，所以本机实测证书 SAN 写的是 `IP:127.0.0.1,IP:10.0.2.2,DNS:localhost`；公网机不要照抄 `10.0.2.2`。

### 1.5 写 `.env`

```bash
cd ~/huolong/server
cp .env.example .env
nano .env
```

关键项（其余保持默认即可）：

```ini
PORT=8080
HOST=0.0.0.0
TLS_CERT_FILE=/app/certs/server.crt
TLS_KEY_FILE=/app/certs/server.key
ALLOW_DEV_COMMANDS=0
```

- `PORT` 是宿主机与容器内同一个端口（compose 写的是 `${PORT}:${PORT}`），与安全组放行的端口一致。
- 两项 TLS 都非空 → 同端口 `https + wss`（单端口）；都留空 → 明文 `http + ws`（只许内网调试）。
- 生产 **必须** `ALLOW_DEV_COMMANDS=0`（关掉 `room.reset` 等开发指令）。
- 其余风控默认值：`MAX_CONN_PER_IP=8`、`FRAMES_PER_SEC=20`、`CREATE_ROOM_PER_MIN=5`、`JOIN_ATTEMPT_PER_MIN=10`、`PASSWORD_FAIL_THRESHOLD=5`、`PASSWORD_FAIL_LOCK_MS=600000`、`TOKEN_TTL_HOURS=72`。

### 1.6 起服务

```bash
cd ~/huolong/server
mkdir -p data backups
docker compose up -d --build
docker compose ps                 # 等 STATUS 变 healthy（start_period 15s + interval 30s）
docker compose logs --tail=50
```

看到 `server.tls`（certFile/keyFile）、`server.listening`（`tls:true`）、`boot.ready` 即成功。

**查看日志 / 重启策略**：

```bash
docker compose logs -f --tail=100 huolong-server    # 实时跟踪（Ctrl+C 退出，不影响容器）
docker compose logs --tail=200 huolong-server       # 看最近 200 行（JSON 结构化，token/密码/手牌已打码）
docker compose ps                                   # STATUS 应为 Up ... (healthy)
docker compose restart huolong-server               # 手动重启（进程级；改了 .env/证书请用下面的 --force-recreate）
```

- `docker-compose.yml` 已写 `restart: unless-stopped`：容器异常退出或宿主机重启（Docker 服务 `enabled`，get.docker.com 安装脚本默认开）会自动拉起；只有你手动 `docker compose stop` 才不拉。
- 容器有 healthcheck（每 30s 调 `node dist/healthcheck.js` 打 `/healthz`，`start_period 15s`），`docker compose ps` 里可见 `healthy / unhealthy`。
- 改 `.env` 后 `restart` 不重新读 env，要 `docker compose up -d --force-recreate huolong-server`。

验证：

```bash
curl -sk https://127.0.0.1:8080/healthz
# 期望：{"ok":true,"rooms":0,"uptimeMs":...,"tls":true}
docker compose exec -T huolong-server node dist/tools/db-backup.js verify /app/data/huolong.db
```

> 宿主机没装 curl 时用 `docker compose exec -T huolong-server node dist/healthcheck.js`；compose 的 healthcheck 就是它。

### 1.7 Android 客户端怎么填「公网 IP:8080」加入房间

> 一句话：**地址栏写 `wss://<公网IP>:8080`（`wss://` 前缀不能省，端口写 8080），证书指纹栏粘贴服务器 `server/certs/pin.txt` 整串，然后进大厅建房/输 6 位房间码加入。**
> 全程只用 IP 直连，不用域名、不经过 80/443、没有公开网页。

1. 手机装 `dist/datong-huolong-0.6.3-release.apk`（真机安装时允许「安装未知来源应用」；签名/打包步骤见 §6）。
2. 打开 App，连接页三栏按下表填（**大小写、斜杠不能错**）；0.6.3 默认已预填测试服 `wss://101.33.228.31:8080` 与云指纹，换自己的服务器时改地址/指纹，或点「**填入测试服（101.33.228.31:8080）**」一键恢复：

   | 栏位 | 填什么 | 示例 |
   |---|---|---|
   | 服务器地址 | `wss://<公网IP>:8080` | `wss://1.2.3.4:8080` |
   | 证书指纹（wss 自签证书必填） | 服务器上 `cat server/certs/pin.txt` 的整串（`sha256/` + 44 字符） | `sha256/X9Rpm3AMsF0BfGkSKrlp99FR4chXeaGGBl1LUojwMYs=` |
   | 昵称 | 2~8 个字，随便 | `老王` |

   - **必须写 `wss://`**：App 对不带协议头的输入（如只写 `1.2.3.4:8080`）会按 `ws://` 处理，而 release 包禁明文 → 直接报「当前安装包不允许明文连接，请改用 wss:// 并填写证书指纹」（见 §9.4）。
   - 端口不能省：写 `wss://1.2.3.4` 会被补成 8443（错端口）。就写 `wss://1.2.3.4:8080`。
   - 指纹留空会报「服务器证书不受信任」（自签证书不认）。
3. 点「连接服务器」→ 连接中按钮下方显示进度与「取消连接」；11 秒连不上会自动停下并红条提示「连接超时（11 秒）…」（不会无限转圈，改完地址/安全组再连即可）→ 进大厅后顶部显示「已连接 wss://<IP>:8080」。
4. 建房/加入：昵称在连接页已填好（进大厅后顶部还能改）；大厅分两块——「创建房间」填房间密码（4~32 位）点「建房并成为房主」→ 房间等待页出现 6 位房间码（房主可踢人/解散）；其余三人在「加入房间」里填 **房间码 + 房间密码** → 点「加入房间」入座（座位按进房先后排 S0~S3）。0.6.2 横屏宽屏时创建/加入两栏并排，竖屏为上下堆叠。
5. 四人到齐后各自点「准备」→ 四人全准备后房主点「开始对局」（或由房主发起开始）→ 进入发牌/亮主。全程只用 App 内置牌桌，不依赖任何网页/域名/80/443。
6. **单人机器人测试（0.6.1+）**：建房后在等待页点「**机器人补位（补满 N 个空位）**」→ 空位自动补成 `机器人1/2/3`（显示「已准备 · 机器人」）→ 房主点「准备」→「开始对局」。机器人会自动亮主（若真人手里没大王且 4 秒无人亮主，由第一个持王的机器人亮 1 张）、自动埋底、自动跳过扣王、自动出牌；单人即可打完整局、看结算并进入下一局。想换真人时在等待页点机器人座位的「移出机器人」即可释放座位。
7. **横竖屏切换（0.6.2）**：连接页、大厅、等待页、牌桌右上角都有「竖屏 / 横屏」按钮，点一下立即旋转并自动重排（横屏牌桌：左牌桌 + 右信息/手牌；竖屏：上牌桌 + 下手牌）；手机系统自动旋转同样生效。
8. **提示出牌（0.6.3）**：轮到自己出牌时，牌桌底部操作栏点「**提示**」→ 自动选中一组合法牌并在下方显示「提示 i/N · 单张/对子/三张 · 可出」，连点「提示」循环切换候选；确认后点「出牌」。提示按合法规则生成并优先保留大牌/分牌/主牌，仍由服务端校验。
9. **语音播报（0.6.3）**：牌桌顶栏「**语音开 / 语音关**」一键切换并记住偏好；开启后会播报“轮到你出牌（含跟几张/跟什么花色）”、亮主/埋底/扣王/开始出牌、第 N 局结算胜负与升级。需要手机装有中文 TTS 语音引擎；没有引擎时静默降级不报错。
10. **邀请好友（0.6.3）**：等待页点「**邀请好友加入房间**」→ 弹窗显示房间码、房间密码、内测服地址（**不含下载链接**）→「复制邀请」发到微信群，或「系统分享」选微信/QQ。好友须已私下拿到内测 APK，凭房间码+密码进房。
11. **下一局不中断（0.6.3）**：一局结算后 6 秒自动开下一局；若结算瞬间手机息屏/切后台导致短暂断线，服务端宽限最长约 2 分钟，重连即立刻续开；也可在结算面板点「**立即开始下一局**」（无需等倒计时）。宽限超时回等待页时仍可点「继续下一局」。

> 填错指纹时 App 会**立刻停下**并弹出红条：
> 「连不上服务器：证书指纹不匹配，已拒绝连接（服务器换了证书或指纹填错）」——改对指纹再点连接即可。
> 若提示「证书与服务器地址不匹配」→ 证书 SAN 没写你填的 IP，回 §1.4 重签并重新分发指纹。
> 若提示「服务器证书不受信任」→ 没填指纹连了自签证书，填指纹即可。
> 若一直「第 N 次重连，N 秒后重试」→ 网络层就没连上：查安全组 8080 是否放行、服务器/容器是否在跑（§9）。

---

## 2. 证书与指纹（wss 的信任模型）

### 2.1 为什么不用正规 CA

没有域名就没法签 Let's Encrypt；自签证书靠 **App 侧固定公钥指纹（SPKI SHA-256）** 建立信任：

- 服务端：同一端口起 `https + wss`，用 `server.crt/server.key`。
- 客户端（`android/.../net/WsClient.kt` 的 `PinTrustManager`）：
  1. TLS 握手阶段在 `checkServerTrusted` 里自己算叶子证书 `sha256(公钥 SPKI)`，与玩家填的指纹逐字节比较，不等直接抛 `CertificateException("证书指纹不匹配…")`；
  2. 再把叶子证书交给 OkHttp `CertificatePinner.check(host, leaf)` 做第二道同口径校验；
  3. 系统默认的主机名校验照常生效（SAN 必须含连接用的 IP）。
- 效果：服务器换证书、有人中间人换假证书、玩家指纹填错 → **握手即拒**，服务端连 `conn.open` 日志都不会出现；
  TLS 保护的是整条链路（含房间密码、token、手牌单播帧）。

### 2.2 换证书 / 换 IP 的流程

```bash
cd ~/huolong
./scripts/gen-cert.sh --force --out server/certs --san IP:<新IP>,IP:127.0.0.1,DNS:localhost --days 3650
cat server/certs/pin.txt          # 新指纹，发给所有玩家
cd server && docker compose restart huolong-server   # 证书是只读挂载文件，重启进程即读到新文件
# 若重启后仍提示指纹旧（少见）：docker compose up -d --force-recreate huolong-server
```

**换证书期间所有玩家都要把新指纹填进去再重连**；旧指纹会被直接拒绝（这是预期行为，不是故障）。

### 2.3 证书过期

自签默认 3650 天；到期前重复 §2.2（`--force`）。App 端没有证书有效期告警，靠运维日历提醒。

### 2.4 公网 IP 变了

证书 SAN 写死 IP → IP 变了必须重签（§2.2），并通知玩家改地址里的 IP + 新指纹。

---

## 3. 备份与恢复

三个根目录脚本（`scripts/`，**本机没有 bash 未实跑，云机 Ubuntu 直接可用**；其调用的 `dist/tools/db-backup.js` 已在本机演练中实跑通过）：

| 脚本 | 作用 | 关键点 |
|---|---|---|
| `scripts/gen-cert.sh` | 生成自签证书 + pin.txt | 依赖 openssl；没 openssl 用 `node server/dist/tools/selfcert.js` |
| `scripts/backup.sh` | SQLite 在线热备（服务不停）+ 完整性校验 + 按天清理 | 用 `better-sqlite3` 的 Online Backup API，WAL 已提交事务进快照 |
| `scripts/restore.sh <备份文件>` | 校验备份 → 停服 → 旧库改名留底 → 覆盖 → 起服 → 等 healthy → 容器内复核 | 旧库留成 `data/huolong.db.before-restore-<TS>` |

### 3.1 备份

```bash
cd ~/huolong
./scripts/backup.sh
# 产物：server/backups/huolong-YYYYmmdd-HHMMSS.db
```

环境变量：

| 变量 | 默认 | 说明 |
|---|---|---|
| `MODE` | `auto` | `auto` = 容器 `huolong-server` 在跑就走 `docker compose exec`（容器内 `node dist/tools/db-backup.js backup /app/data/huolong.db /app/backups/<名>`），否则走本机 node；`docker` / `node` 强制指定 |
| `KEEP_DAYS` | `14` | `find -mtime +N -delete` 清理 `server/backups/huolong-*.db`；`<=0` 不清理 |
| `SERVER_DIR` | `<脚本>/../server` | 服务端目录 |
| `DB_PATH` | `server/data/huolong.db` | 仅 `node` 模式用 |

脚本会检查输出里含 `"ok":true`（integrity_check=ok）才算成功，失败会非零退出并提醒**不要删旧快照**。
`server/backups/` 已由 `docker-compose.yml` 挂进容器 `/app/backups`，容器内外看到的是同一批文件。

**定时备份**（云机 crontab，每天 04:30，保留 14 天）：

```bash
( crontab -l 2>/dev/null; echo "30 4 * * * cd \$HOME/huolong && KEEP_DAYS=14 ./scripts/backup.sh >> server/backups/backup.log 2>&1" ) | crontab -
```

手工等价命令（容器里，演练与本机都按这个口径验证过）：

```bash
docker compose exec -T huolong-server node dist/tools/db-backup.js backup /app/data/huolong.db /app/backups/huolong-manual.db
docker compose exec -T huolong-server node dist/tools/db-backup.js verify /app/backups/huolong-manual.db
# 校验输出样例：{"ok":true,"integrity":"ok","rooms":1,"sessions":4,"archives":0,"sizeBytes":40960}
```

> 备份文件建议定期再拉一份到云机之外（`scp ubuntu@<IP>:~/huolong/server/backups/huolong-*.db .`），云盘本身也会坏。

### 3.2 恢复（同一台机回滚）

```bash
cd ~/huolong
./scripts/restore.sh server/backups/huolong-20261216-101500.db
```

流程：`[1/5]` 校验备份 → `[2/5]` `docker compose stop huolong-server` → `[3/5]` 旧库改名 `data/huolong.db.before-restore-<TS>`、删 `-wal/-shm`、覆盖、`chmod 644`、`chown 1000:1000` → `[4/5]` `up -d` → `[5/5]` 轮询 `docker inspect .State.Health.Status` 变 `healthy`，最后容器内 `verify /app/data/huolong.db`。
`HEALTH_TIMEOUT` 默认 60s；失败会打印容器最后 40 行日志并以非零退出，同时告诉你旧库副本在哪。

`MODE=node`（裸机 node 起服）时：校验 + 覆盖 + 留旧副本，**不自动起服**，需先停服再执行、恢复完自己 `node dist/index.js`。

---

## 4. 迁移 Runbook（A 机 → B 机）

适用：试用到期、换机房、IP 更换、迁移到 Oracle 免费机。

### 4.1 要带走的东西

| 文件/目录 | 说明 |
|---|---|
| `server/.env` | 配置（PORT、TLS 路径、风控） |
| `server/data/huolong.db`（或其热备快照） | 房间、会话、归档、积分等级都在里面 |
| `server/certs/{server.crt,server.key,pin.txt}` | 或者到 B 机按新 IP 重签（推荐，然后通知玩家新指纹） |
| `server/docker-compose.yml`、源码 | 同版本代码（最好 git 标签/同一发布包） |

**手牌不落盘**是设计口径：服务端只在内存里持有本局手牌。所以从 A 的热备恢复后：
进行中的那一局**作废**，房间回 `WAITING`（4 个座位、token、比赛累计的 `roundNo/trumpSuit/dealerSeat/level/levels/scores` 全部保留，4 个座位的 ready 清零）；
**重启后第一个重连回该房间的人**会收到一次性的 `game.aborted { reason: "server_restart" }`（其余人没有），
四人重新「准备」→ 房主「开始」→ 进入**下一局**（第 2 局起免亮主，主花色沿用 `match.trumpSuit`，直接发牌→埋底→扣王→出牌），可正常打满 39 墩并结算。
这是 2026-12-16 演练实测通过的行为，见 `docs/05-迁移演练记录.md`。

### 4.2 步骤

**A 机（在线，服务不停）**

1. `cd ~/huolong && ./scripts/backup.sh` → 记下产物 `server/backups/huolong-<TS>.db` 与输出里的 `"ok":true`。
2. `sha256sum server/backups/huolong-<TS>.db` 记下哈希，传完在 B 机复核。
3. 把备份 + `server/.env` + `server/certs/` + `server/docker-compose.yml` 拷到 B 机（`scp`）。

**B 机（新机）**

4. 按 §1.1 安全组只开 22 + 8080；按 §1.2 装 Docker；按 §1.3 传代码。
5. 证书：优先按 B 机新 IP **重签**（§1.4）→ 得到新 `pin.txt`；若 IP 没变可直接用 A 机带过来的 `certs/`。
6. `.env` 按 B 机填好（`PORT=8080`、`TLS_CERT_FILE=/app/certs/server.crt`、`TLS_KEY_FILE=/app/certs/server.key`、`ALLOW_DEV_COMMANDS=0`）。
7. 放库：`mkdir -p server/data server/backups && cp huolong-<TS>.db server/data/huolong.db`（或先放 `backups/` 再走 `restore.sh`）。
8. 起服：`cd server && docker compose up -d --build && docker compose ps`（等 healthy）。
9. 复核：`curl -sk https://127.0.0.1:8080/healthz` 期望 `rooms>=1, tls:true`；`docker compose logs | grep rooms.restored` 应显示恢复的房间数；`docker compose exec -T huolong-server node dist/tools/db-backup.js verify /app/data/huolong.db` 应 `"ok":true`。
10. 通知玩家：地址改 `wss://<B机IP>:8080`，指纹改成 B 机 `pin.txt`，连上后进原房间（token 失效的话用房间码 + 密码重进）→ 四人重新准备 → 继续下一局。
11. A 机观察 1~2 天无回连后再释放（到期回收前留好最后一份备份到本地）。

### 4.3 回滚

B 机异常：直接把 §4.1 的备份 + 旧 `.env`/`certs` 放回 A 机走 4.2 的 7~10 步（或 A 机未动过数据，直接 `docker compose up -d` 起 A）。

---

## 5. 日常运维速查

```bash
docker compose ps                                   # 状态 / 端口
docker compose logs -f --tail=100 huolong-server    # 结构化 JSON 日志（token/密码/手牌均打码）
docker compose restart huolong-server               # 重启
docker compose up -d --build                        # 升级版本（保留 ./data ./certs ./backups）
docker stats --no-stream huolong-server             # 资源占用（限 512MB）
curl -sk https://127.0.0.1:8080/healthz             # 健康检查
```

| 现象 | 排查 |
|---|---|
| App 提示「证书指纹不匹配…」 | 玩家填的指纹 ≠ 当前 `server/certs/pin.txt`；或换过证书没通知；`server.log` 里**不会**有这次 `conn.open`（TLS 层就拒了） |
| App 提示「证书与服务器地址不匹配」 | 证书 SAN 里没有玩家填的 IP；重签 §2.2 |
| App 提示「当前安装包不允许明文连接」 | release 包已关闭明文（`usesCleartextTraffic=false`），必须 `wss://` + 指纹 |
| App 连接后被自动重连 | 网络类失败（断网/服务没起）App 会退避重连 1s→2s→4s→8s→15s；TLS/指纹类失败**不重连**，直接弹红条 |
| `curl https://…/healthz` 无响应 | `docker compose ps` 是否 healthy；安全组是否放行 8080；`PORT` 与安全组是否一致 |
| 端口被占 | `sudo ss -lntp | grep 8080`；改 `.env` 的 `PORT` 并同步安全组 |
| 房间丢了 | 服务端重启后进行中的一局作废回 `WAITING`（手牌不落盘），这是预期；房间/会话/比赛积分在 SQLite 里不丢 |
| 磁盘/备份太大 | `KEEP_DAYS` 调小；备份是单文件快照，体积 ≈ 库大小 |

---

## 6. APK 打包与签名

### 6.1 签名材料（已有，务必备份 + 保密）

| 文件 | 说明 |
|---|---|
| `android/keystore/huolong-release.jks` | release 签名 keystore（约 3.6KB） |
| `android/keystore.properties` | 四个字段：`storeFile`（相对 `android/` 的 keystore 路径）、`storePassword`、`keyAlias`、`keyPassword`（**明文密码**） |

- 两者都不进版本库（`.gitignore` 已忽略）；**丢了 keystore/密码就不能再给已装用户升级同签名包**（只能卸载重装）。请离线备份一份（U 盘 + 密码管理器）。
- 当前证书 DN：`CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`；证书 SHA-256：`0affe200c84353d764c2de6aad93c69613f6ad08d4a08cad9b924fafbe638444`。

### 6.2 新建 keystore（仅当重新起个项目/换签名时）

```powershell
& "C:\Users\tong\.android-toolchain\jdk\jdk-17.0.21.1+2\bin\keytool.exe" -genkeypair -v `
  -keystore android\keystore\huolong-release.jks -storetype PKCS12 -alias huolong `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -dname "CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN"
```

然后把 alias/密码写进 `android/keystore.properties`（模板）：

```properties
storeFile=keystore/huolong-release.jks
storePassword=<你的 keystore 密码>
keyAlias=<你的 alias>
keyPassword=<你的 key 密码>
```

### 6.3 出包（本机实测命令）

发版前先改 `android/app/build.gradle.kts` 的 `versionCode`（每次 +1）与 `versionName`。

```powershell
$root = "C:\Users\tong\.android-toolchain"
$env:JAVA_HOME = "$root\jdk\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "$root\sdk"
& "$root\gradle\gradle-8.9\bin\gradle.bat" -p "C:\Users\tong\Doubao\chats\2026-12-15\new-chat-2\android" `
    --console=plain --no-daemon testDebugUnitTest assembleRelease
Copy-Item android\app\build\outputs\apk\release\app-release.apk dist\datong-huolong-0.6.3-release.apk -Force
```

- 有 `keystore.properties` 时 `assembleRelease` 自动挂 `signingConfigs.release`；缺了它打出来的是未签名包（不能装/不能用）。
- 校验：

```powershell
$bt="$root\sdk\build-tools\35.0.0"
$env:JAVA_HOME = "$root\jdk\jdk-17.0.21.1+2"
& "$bt\apksigner.bat" verify --print-certs dist\datong-huolong-0.6.3-release.apk
& "$bt\aapt.exe" dump badging dist\datong-huolong-0.6.3-release.apk | Select-String "package:|uses-permission:"
Get-FileHash dist\datong-huolong-0.6.3-release.apk -Algorithm SHA256
```

- 0.6.3 实测：APK **7,062,086 字节**；SHA256 `564E31556011D54D8F10E21DDF8204EE20ED69649957239D592F0F6F146DA9E8`；
  `versionCode=11 versionName=0.6.3`；minSdk 24 / targetSdk 35；权限 `INTERNET`、`ACCESS_NETWORK_STATE`、`VIBRATE`（另加 AndroidX 自动声明的 `com.datong.huolong.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；0.6.3 新增 `<queries>` 查询 TTS_SERVICE 不算权限）；release manifest `usesCleartextTraffic=false`（只允许 wss/https）；
  `apksigner verify --print-certs` 通过，证书 DN `CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`，证书 SHA-256 `0affe200c84353d764c2de6aad93c69613f6ad08d4a08cad9b924fafbe638444`（与 0.6.0/0.6.1/0.6.2 同一签名）；
  Android 单测 **26 个**全过（HandRulesTest 16 / CertPinTest 3 / TlsPinTest 7）；服务端 0.6.3 单测 **88 个**全过。
- 0.6.2 历史记录：7,045,642 字节；SHA256 `9E972DD2B1DF07D994CF33FC41613F5B86C0799082359121235E19E2E79CD955`；`versionCode=10 versionName=0.6.2`。
- 0.6.1 历史记录：6,993,142 字节；SHA256 `B7BB93E1C26592E21934C9C1776C20ED0B0F535CD05D4D6CAA4DAF21EB37DA94`；`versionCode=9 versionName=0.6.1`。
- 0.6.0 历史记录：6,993,142 字节，SHA256 `ED01C194E413E2C17ABC62F1F813755159242AF31E5F80CCCA81BC50C1F50148`，`versionCode=8 versionName=0.6.0`。
- **每次发版把 APK 的 SHA256 公告给玩家**（或面对面用微信/QQ 原文件发送），让玩家装前核对。

### 6.4 安装

```powershell
# 模拟器/真机（USB 调试或 adb connect）
adb -s 127.0.0.1:5555 install -r dist\datong-huolong-0.6.3-release.apk
# 或直接发 APK 给对方点开安装（需允许「安装未知来源应用」）
```

---

## 7. 阶段 6 验收对照

| 验收项 | 状态 | 证据 |
|---|---|---|
| 新机从零部署成功（≤30 分钟） | ⚠️ 未在真实云机实跑 | 步骤 §1；等价演练：本机 Node 两份部署拷贝 A/B 起服并跑通（`docs/05-迁移演练记录.md` 一、） |
| 安全组只开 SSH + 业务端口 | ⚠️ 文档化 | §1.1 清单；compose 只映射一个 `${PORT}` |
| wss 指纹固定生效（换证书应拒连） | ✅ 单测 + 模拟器实测 | `server/test/tls.test.ts` 8 用例、`TlsPinTest` 7 用例；`docs/05-迁移演练记录.md` 二、：错误指纹 → 弹出「证书指纹不匹配，已拒绝连接…」且服务端无 `conn.open`；换证书（CERT_B）同理由单测覆盖 |
| A 机备份 → B 机恢复后可继续对局 | ✅ 本机等价演练 | `scripts/drill-migration.mjs` 12 步全过（`docs/screens/stage6/drill/report.json`）：备份=恢复 sha256 一致；B 机四个 token 重连回原座位并打满第 2 局结算 |
| 试用到期迁移全流程有实测记录 | ✅ 演练记录 + 本文 Runbook | `docs/05-迁移演练记录.md`（含未实跑项与原因） |
| release 签名 APK | ✅ | `dist/datong-huolong-0.6.3-release.apk`（§6.3 实测值，versionCode 11 / 0.6.3） |
| 横竖屏切换 + 美术重做（0.6.2） | ✅ | BlueStacks 实测横屏/竖屏连接页、大厅、等待页、牌桌切换与牌面渲染（`docs/screens/v062/`） |
| 提示出牌 / 语音播报 / 邀请好友 / 首局后续打 BUG 修复（0.6.3） | ✅ | 服务端 0.6.3 已部署；BlueStacks 公网实测两局 76 次提示出牌、首局结算 6 秒自动开第 2 局、第 2 局升 1 级（4:3）并点「立即开始下一局」进第 3 局、邀请弹窗/复制、语音开关；证据 `docs/screens/v063/`（语音实际发声受模拟器无 TTS 引擎限制，待真机复测） |
| 备份/恢复脚本 | ⚠️ 未实跑（本机无 bash） | 脚本人工审查；其核心 `dist/tools/db-backup.js backup/verify` 已在演练与模拟器测试中实跑 |
| 服务端单测 | ✅ 88 个全过 | room 21 / game 37 / session 20 / tls 8 / tools 2 |
| Android 单测 | ✅ 26 个全过 | HandRulesTest 16 / CertPinTest 3 / TlsPinTest 7 |

---

## 8. 内测检查清单（18 项，逐项打勾）

> 四人一桌，一人当记录员。带 ✅ 的表示已有自动化覆盖/实测过；其余给「怎么验 + 看到什么算过」。
> 桌面已经跑通一轮完整实测的样本见 `docs/05-迁移演练记录.md` 二、与 `docs/screens/stage6/e2e-wss/`。

| # | 项 | 怎么验 | 通过标准 | 已有覆盖 |
|---|---|---|---|---|
| 1 | **创建房间** | 大厅「创建房间」填房间密码（4~32 位）→ 点「建房并成为房主」 | 进房间等待页；顶部显示「房间 XXXXXX」（6 位大写字母数字）；自己坐 S0 带「房主」标，其他人显示「等待加入」 | 房间单测 + 实测 |
| 2 | **加入** | 其余三人在大厅「加入房间」填 6 位房间码 + 密码 → 点「加入房间」；可故意先输错一次密码 | 正确：依次入座 S1/S2/S3，等待页四人名牌同步；错密码：红条提示密码错误、留在原地；满 4 人后第 5 人报「房间已满」 | room.test 14 用例 |
| 3 | **发牌** | 四人全点「准备」→ 房主按钮变「开始对局」→ 点它 | 进「亮主中 · 第 1 局」；每人手牌 39 张（底部「共 39 张牌，主牌 M 张」），别人只显示「39 张」看不到牌面；底牌 6 张暂不可见 | 162 张/300 分守恒等单测 + 实测 |
| 4 | **翻主（亮主/定主）** | 第 1 局 12 秒窗口：有大王者点选 1 张大王 → 点「亮主」；有 2 张的可等 1 张出现后点 2 张选「反主」；也可四人都不点看超时 | 亮主后公告「SX 亮主 1 张」；窗口结束顶部「主 ♥ 红桃」等主花色亮起，亮主方成为庄家（带「庄」）；2 张反主按「最后一张大王的后一张非王牌」定花色；无人亮主 → 提示「无人亮主，重新发牌」重发（最多 5 次，之后用底牌第一张非王的花色兜底）；第 2 局起无此阶段，主花色沿用 | session/game 单测 + 模拟器实测（首窗超时重发 → 第二副牌亮主成功） |
| 5 | **扣底（收底 + 埋底）** | 庄家手牌变 45 张 → 选正好 6 张（可含大王）→ 点「埋底 6/6」 | 未选满 6 张按钮不可点；选大王出现黄色提醒，埋完公告「XX 扣了 N 个大王」；埋底后庄家手牌回 39 张、底牌 6 张落定；随后进入 15 秒扣王窗口（手里有王的可扣/不扣，没王的只有「不扣」） | session/zhaixing 单测 + 实测（1 大王+5 副牌埋底） |
| 6 | **出牌** | 庄家先出；轮到自己选牌点「出牌」；故意试一次错花色/错张数 | 首家只能单/对/三张；跟牌有首家花色必须跟同花色同张数（对子可以拆两张散牌跟）；无该花色可毙（主牌张数一致）或垫任意副牌/主牌；不同牌型不能压；非法选牌按钮禁用并给提示，真发出被拒时红条显示 `ERR_ILLEGAL_PLAY`；每墩四家牌贴在自己方位，新墩清空；超 60 秒未出自动托管出最小合法牌 | game/follow/pattern 单测 + 模拟器 39 墩实测无一次非法 |
| 7 | **抓分** | 每墩有 5/10/K 时看中央提示与顶栏 | 5=5 分、10=10 分、K=10 分；一墩结束中央「上墩：XX 拿下 +N 分」；顶栏「闲家 x/120」只在闲家（抓分方）赢墩拿分时累加；全场 300 分守恒（闲家墩分 + 庄家墩分 + 底分 = 300） | score/session 单测 |
| 8 | **抠底** | 看最后一墩（第 39 墩）归属 | 最后 1 墩由闲家赢 = 抠底成功：底牌里的分 ×2 计入闲家总分（**无论闲家用几张牌抠底都只翻一倍**）；最后一墩由庄家方赢 = 保底：底牌分不计入闲家 | settle 单测 + 迁移演练（laodi=true 走通） |
| 9 | **升级** | 看结算面板「升级」一行 | <120 且未抠底：庄家方升 1 级（底有 N 大王 → 摘星 3N 级**覆盖**常规 1 级）；<120 且被抠底：庄家方不升、闲家坐庄；≥120 未抠底：闲家坐庄不升；≥120 且抠底：闲家坐庄升 1 级（底有 N 大王则 3N 级）；光头=0 分无特殊规则；主花色一直沿用到打过 A | game/settle + session 单测；模拟器实测摘星 1 大王升 3 级 3→6 |
| 10 | **结算** | 打完 39 墩看结算面板；等 6 秒；再验一次打到 A | 面板给出：闲家墩分 / 抠底或保底 / 底牌牌面 / 胜方 / 升级原因 / 双方级别 / 积分（升 1 级 ±10、2 级 ±20…）/ 下局庄家（庄家方胜→对家当庄；闲家胜→庄家下家当庄）；6 秒后自动进下一局；升到 A 并赢下 → 整场结束回等待大厅并显示「本场结束」 | settle 单测 + 实测（115 分保底成功→摘星+3、+30/−30、下局 S1） |
| 11 | **断线重连** | 对局中任意一人开飞行模式/关 Wi-Fi 20 秒再恢复；另一人杀 App 重开；再做一次服务端 `docker compose restart huolong-server` | 网络断：界面显示「第 N 次重连…」1/2/4/8/15 秒退避，恢复后带 token 回原座位，手牌、当前墩、倒计时、分数自动补回（`game.sync`），期间服务端托管不卡桌；**服务端重启**：进行中那局作废回准备页，房间级别/主花色/积分保留，第一个重连者收到「服务端重启，本局作废」提示，四人重准备后直接开下一局（免亮主） | room 重连/token 单测 + 本机迁移演练 4 token 重连 |
| 12 | **踢人** | 等待页（未开局）房主点其他座位上的「移出」 | 被移出者立刻弹回大厅并提示被房主移出，座位释放可再进；房主不能移出自己；开局后无此按钮 | room.test（房主踢人后座位释放） |
| 13 | **解散** | 等待页房主点「解散房间」并确认 | 房间立即解散，线上成员全部回大厅并收到提示；该房间码作废（再拿旧码加入报「房间不存在」）；服务端记录 `room.destroyed` 并清理房间数据 | room.test（解散） |
| 14 | **机器人测试（0.6.1）** | 单人建房 → 等待页点「机器人补位（补满 N 个空位）」→ 房主点「准备」→「开始对局」；再测一次等待页「移出机器人」换真人 | 等待页出现 `机器人1/2/3`「已准备 · 机器人」，按钮变「已坐满 4/4 · 可移出机器人换真人」；无需真人也能开局；无真人亮主时 4 秒后持王机器人自动亮 1 张大王；机器人自动埋底、800ms 自动跳过扣王、1.5 秒自动出牌；真人超时由服务端托管；39 墩结算后 6 秒自动开下一局；真人离开且无在线真人时：0.6.3 起先宽限重试约 2 分钟，仍无人重连才回等待页（0.6.1 为立刻回等待页） | 服务端新增 7 用例（room 5/session 2）+ 云端模拟器 0.6.1 实测（`docs/screens/bots-e2e/report.json`）；0.6.3 宽限见第 18 项 |
| 15 | **横竖屏切换 + 美术（0.6.2）** | 连接页 / 大厅 / 等待页 / 牌桌分别点右上角「竖屏」/「横屏」按钮；观察扑克牌、牌桌、结算面板 | 每页都能一键旋转且不丢连接/不丢已选牌；横屏宽屏大厅/等待页双栏、牌桌左桌右牌（12 张/行），竖屏上下布局（16 张/行）；牌面米白纸感、主牌金边「主」角标、大王深红/小王墨青、选中上浮金边；结算底牌清晰可读 | BlueStacks 0.6.2 实测（`docs/screens/v062/01~17*.png`） |
| 16 | **连接超时/取消 + 规则页 + 回合提醒（0.6.2）** | 连接页填一个不可达地址点连接，11 秒内观察；连接中点「取消连接」；牌桌点「规则」；轮到自己时观察震动/提示音 | 连接中出现进度与「取消连接」；连不上 11 秒后自动停并提示「连接超时（11 秒）…」；取消后立刻停止且按钮恢复；规则弹窗可滚动查看牌型/大小/跟牌/亮主反主/抠底升级/摘星；轮到自己震动 220ms+提示音，剩 10s/5s 短震；牌桌不息屏 | 0.6.2 代码实现 + BlueStacks 实测 |
| 17 | **提示出牌 / 语音播报 / 邀请好友（0.6.3）** | 等待页点「邀请好友加入房间」→ 复制邀请；牌桌 PLAYING 轮到自己时连点「提示」→「出牌」；顶栏点「语音开/语音关」；结算页观察「立即开始下一局」 | 邀请弹窗含房间码/密码/服务器地址且**无下载链接**，复制后面板消息可直接粘贴；「提示」选中合法牌并显示「提示 i/N · 单张/对子/三张 · 可出」，连点循环候选，出牌被服务端接受；语音开关可切换并持久化，真机中文语音播报轮到你/阶段/结算；结算页有「立即开始下一局」按钮且点击约 2 秒进下一局 | Android 26 单测（含 `suggestPlays` 5 个）+ BlueStacks 公网实测 76 次提示、邀请复制、语音开关、手动开下一局（`docs/screens/v063/`）；实际发声需真机有中文 TTS 引擎 |
| 18 | **首局后自动续打与宽限续开（0.6.3）** | 打完第 1 局看 6 秒后是否自动进第 2 局（庄家/级牌/级别/积分按规则更新）；在结算后立刻按 Home 切后台 10 秒再回来；或将一局打完点「离开」 | 第 1 局结算 6 秒后自动开第 2 局，级牌按升级后数值、主花色沿用第 1 局；短暂断线/切后台后重连立即续开，不直接回等待页；服务端无“结算后瞬间 `abortRound('no_human_online')`”停局；超时约 2 分钟后才回等待页并保留「继续下一局」兜底 | 服务端 88 单测（含宽限重试与 `room.nextRound` 2 个新用例）+ BlueStacks 公网实测第 1→2→3 局 + 云端日志 `room.nextRound.deferred` |

> 补充两条常被问到的验收：**房间码/密码校验**（输错房间码 → 「房间不存在」；输错密码 → 密码错误，连续错 5 次锁 10 分钟）；**手牌隔离**（任何一台的公告/屏幕/抓包都看不到别人的牌面与牌 id）。

---

## 9. 常见问题排查（FAQ）

### 9.1 连不上（界面一直「连接中…」或「第 N 次重连，N 秒后重试」）

症状：App 在连接页退避重连，大厅进不去。
原因：网络层没通（TLS 层之前就失败），App 侧无法区分是哪一段，按下面顺序从服务器往手机查：

1. 服务器本机：`curl -sk https://127.0.0.1:8080/healthz` 应返回 `{"ok":true,…,"tls":true}`。不通 → 看 `docker compose ps`（是否 Up/healthy）、`docker compose logs --tail=50`（有没有 `server.listening`）。
2. 云安全组：见 9.2。
3. 宿主机防火墙：`sudo ufw status` / Oracle 的 iptables；`sudo ss -lntp | grep :8080` 确认 8080 在监听。
4. 从外网测端口：本机 PowerShell `Test-NetConnection <IP> -Port 8080` → `TcpTestSucceeded : True` 才算通。
5. 地址写法：必须 `wss://<IP>:8080`（写全协议头与端口，不要带路径/斜杠结尾）。
6. 服务端日志有没有 `conn.open`：没有 → 包没到/TLS 被拒（证书 SAN、指纹）；有 `conn.open` 又断开 → 看紧随的 `conn.closed` 或协议错误。
7. 手机网络：部分公司/校园 Wi-Fi 封非标端口 8080，换手机流量试。

### 9.2 安全组未放行

症状：服务器本机 `curl -sk https://127.0.0.1:8080/healthz` 正常，但手机/外网 `Test-NetConnection <IP> -Port 8080` 超时（`TcpTestSucceeded : False`）。
处理：云控制台 → 实例 → 安全组/防火墙 → 入方向加一条 **TCP 8080，来源 0.0.0.0/0**（只给熟人内测也可以临时填自己宽带 IP）；确认没把规则加在「出方向」；
Oracle 云有两层：子网 Security List/NSG 放行 8080 **并且** 实例内 `sudo iptables -I INPUT -p tcp --dport 8080 -j ACCEPT`（并持久化）；
阿里云轻量防火墙是独立页面，改完立即生效。**同时确认没有开 80/443**。

### 9.3 端口占用

症状：`docker compose up -d` 报 `Bind for 0.0.0.0:8080 failed: port is already allocated`；或容器起不来反复重启，`logs` 报 `EADDRINUSE`。
处理：

```bash
sudo ss -lntp | grep ':8080'          # 看谁占着（旧 node 进程 / 上次的旧容器 / 其他服务）
docker ps -a | grep 8080              # 旧容器没清掉：docker rm -f huolong-server
docker compose down && docker compose up -d --build
```

若是别的程序占 8080：停掉它；或改 `.env` 里 `PORT=18080` 并同步改安全组与玩家地址（不推荐，内测统一 8080 最省事）。

### 9.4 ws 明文被拒

症状（红条原文）：
- 「当前安装包不允许明文连接，请改用 wss:// 并填写证书指纹」——你把地址写成了 `ws://…`，或只写了 `1.2.3.4:8080`（App 对无协议头的输入会自动补成 `ws://`）；
- 或者服务端根本没开 TLS 时，release 包用 `wss://` 连会变成网络类失败反复重连。

原因：**release 包 `usesCleartextTraffic=false`，只允许 `wss://` / `https://`**（阶段 6 的刻意设计：公网不自签明文跑牌局密码和 token）。
处理：
1. 正常内测：地址改成 **`wss://<IP>:8080`** + 填 `server/certs/pin.txt` 指纹（服务端 `.env` 保持 `TLS_CERT_FILE/TLS_KEY_FILE` 非空）。
2. 只在局域网用 debug 包调试时：服务器 `.env` 把 `TLS_CERT_FILE=`、`TLS_KEY_FILE=` 留空 → `docker compose up -d --force-recreate` → `curl http://127.0.0.1:8080/healthz` 确认（返回里 `tls:false`）→ debug 包填 `ws://<IP>:8080`。**不要把明文服务端暴露在公网**。

### 9.5 Docker 未重启 / 改了配置不生效

症状：改了 `.env`（端口/证书/风控）或换了证书，行为还是旧的。
原因：`docker compose restart` 只重启进程不重建容器环境；`docker compose up -d` 认为镜像/配置没变就不重建。
处理：

```bash
docker compose up -d --force-recreate huolong-server   # 改了 .env / 换证书后：重建容器
docker compose up -d --build                            # 改了代码后：重建镜像
docker compose ps                                       # 看 STATUS 与 PORTS 是否 0.0.0.0:8080->8080/tcp
docker compose logs --tail=50                           # 看 boot.start 里 port/tls 是不是你以为的值
```

另：容器 `restart: unless-stopped` 负责「挂了自动拉起 / 宿主机重启后自启」，前提是 Docker 服务本身开机自启：`systemctl is-enabled docker` 应为 `enabled`；`docker ps -a` 里被 `docker compose stop` 过的容器不会自动起，要 `docker compose start`（或 `up -d`）。

### 9.6 免费服务器到期

症状：到期前 7/3/1 天短信+邮件+控制台提醒；到期后实例被**停机**（端口全不通、SSH 连不上），宽限期过后**自动释放，磁盘数据不可恢复**。
处理：**提前 3~7 天**按 §10 迁移（至少把 `server/.env`、`server/docker-compose.yml`、`server/data/huolong.db`（或 `backups/` 热备）下载到本地）；到期后只能重新领取实例（新 IP）重新部署，旧数据只能靠本地备份恢复。别把唯一备份放在云盘上。

### 9.7 SQLite 权限

症状：容器反复重启；`docker compose logs` 出现 `SQLITE_CANTOPEN`、`EACCES: permission denied`、`attempt to write a readonly database`、`unable to open database file`。
原因：容器内以 uid 1000（node）运行，宿主机 `./data` 目录或 `huolong.db` 属主是 root（比如用 sudo scp/手拷过来的）→ 写不进；或者挂了只读卷。
处理：

```bash
cd ~/huolong/server
ls -ln data data/huolong.db                 # 属主应为 1000:1000
sudo chown -R 1000:1000 data backups certs  # 修正属主（certs 只需容器可读）
chmod 755 data backups && chmod 644 data/huolong.db
docker compose up -d --force-recreate huolong-server
```

`restore.sh` 已经内置 `chmod 644` + `chown 1000:1000`。

### 9.8 房间码冲突

- 服务端建房时生成 6 位大写字母数字房间码，并与现有房间查重、撞了就重抽（`manager.ts` 循环重抽，极极端情况才报 `cannot allocate room code`）；没有公开房间列表，不存在「撞到别人房」的问题——**除非把房间码+密码告诉了外人**。
- 玩家说的「冲突」多半是：**输错码**（提示「房间不存在」，App 会自动转大写）、**房主已解散**（码立刻作废）、**服务器刚重启/迁移**（旧房间若在 SQLite 里会恢复；若未保存则「房间不存在」，重开一间即可）。
- 泄码了：房主在等待页「解散房间」重建，或用「踢人」把不该在的人移出；密码另设一个。
- 不要手改数据库里的房间码，重开一间更干净。

---

## 10. 免费服务器到期迁移步骤（三样文件，照着做）

> 结论先给：**要带走的就三样——`server/.env`、`server/docker-compose.yml`、SQLite 数据文件**（推荐用热备出的 `server/backups/huolong-<TS>.db`；停服后直接带 `server/data/huolong.db` 也可以）；证书 `server/certs/` 建议带走，但**新机 IP 变了必须重签并让玩家换指纹**。到了新机 `docker compose up -d`，然后把 App 连接页的服务器地址改成新 IP。

**旧机（到期前 3~7 天，服务不用停）**

1. 备份 SQLite：
   ```bash
   cd ~/huolong && ./scripts/backup.sh
   # 输出 "ok":true → 产物 server/backups/huolong-YYYYmmdd-HHMMSS.db
   sha256sum server/backups/huolong-*.db | tail -1
   ```
2. 打包三样 + 证书：
   ```bash
   cd ~/huolong
   tar czf huolong-migrate-$(date +%Y%m%d).tgz \
     server/.env server/docker-compose.yml server/backups/huolong-*.db server/certs
   ```
3. 拉到本地留底（双保险）：
   ```powershell
   scp -i "$env:USERPROFILE\.ssh\id_ed25519" ubuntu@<旧IP>:~/huolong/huolong-migrate-*.tgz .
   ```

**新机**

4. 领取新免费实例 → Ubuntu 22.04 → 绑定 SSH 密钥登录 → 安全组只开 **22 + 8080** → 装 Docker（§1.0~§1.2）。
5. 传代码与迁移包，解压：
   ```bash
   scp -r server ubuntu@<新IP>:~/huolong_tmp     # 或同一发布包
   # 新机上：
   mkdir -p ~/huolong && cd ~/huolong && mv ~/huolong_tmp server
   tar xzf huolong-migrate-*.tgz -C ~/huolong    # 覆盖/补齐 .env、docker-compose.yml、backups、certs
   ```
6. 若新机公网 IP 变了（几乎一定变）：按 §1.4 用**新 IP** 重签证书，产出新的 `server/certs/{server.crt,server.key,pin.txt}`；记下 `cat server/certs/pin.txt`。
7. 恢复 SQLite 数据文件：
   ```bash
   cd ~/huolong/server
   mkdir -p data backups
   cp backups/huolong-<TS>.db data/huolong.db      # 用第 1 步的热备文件
   sudo chown -R 1000:1000 data backups certs && chmod 644 data/huolong.db
   ```
8. 核对 `server/.env`（`PORT=8080`、`TLS_CERT_FILE=/app/certs/server.crt`、`TLS_KEY_FILE=/app/certs/server.key`、`ALLOW_DEV_COMMANDS=0`）。
9. 起服并核对：
   ```bash
   docker compose up -d --build
   docker compose ps                                   # healthy
   curl -sk https://127.0.0.1:8080/healthz             # 期望 rooms>=1, tls:true
   docker compose logs | grep -E 'rooms\.restored|server\.listening'
   docker compose exec -T huolong-server node dist/tools/db-backup.js verify /app/data/huolong.db
   ```
10. **修改客户端服务器地址（每位玩家都要做）**：打开 App → 连接页 → 「服务器地址」改成 `wss://<新IP>:8080` → 「证书指纹」换成新机 `pin.txt` 整串 → 点「连接服务器」→ 进大厅后用原 6 位房间码 + 房间密码重进（token 在库里，也可自动回原座位）→ 四人准备 → 继续打（手牌不落盘，迁移时进行中的那局作废，第一位重连者看到「服务端重启」提示；级别、主花色、积分保留，下一局免亮主）。
11. 让新机跑稳 1~2 天后再释放旧实例；把本地那份 tgz 归档留好。

---

## 11. 分发与合规声明（必须遵守）

- **只私下分发**：APK 只在熟人牌友之间私下传递——面对面用微信/QQ 发「原文件」、U 盘/NFC 蓝牙互传、或点对点加密私聊。**不发布任何公开下载链接**（网盘公开链、下载站、论坛附件、GitHub Release、二维码公开贴等一律不发），不做网页下载页。
- **不上架应用商店**：不上华为/小米/OPPO/vivo/应用宝/Google Play 等任何应用商店，也不提交审核（本项目没有 ICP 备案、没有隐私政策页、没有公开运营主体）。
- **不收费、不抽头、不兑换筹码**：App 与服务器端**没有**内购、充值、广告、会员、房卡、提现、筹码/金币交易或任何记费模块；不做任何形式的抽成（抽头）；不提供积分/筹码与现实货币的兑换。积分只是四个熟人之间的一局记分；严禁把本玩法用于赌博或赌资结算。
- **没有公开入口**：服务端不提供公开注册/匿名注册、不提供公开房间列表/匹配/观战/加好友，房间只能靠「6 位房间码 + 房间密码」进；`ALLOW_DEV_COMMANDS=0`；日志已脱敏（token/密码/手牌打码）。
- **玩家安装前核对**：包名 `com.datong.huolong`，版本 `0.6.3 (versionCode 11)`，APK 大小 7,062,086 字节，SHA256 `564E31556011D54D8F10E21DDF8204EE20ED69649957239D592F0F6F146DA9E8`；签名证书 DN `CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`（可用 `apksigner verify --print-certs` 复核）。
- 服务器仅由本人/指定管理员运维，不转卖、不共享实例给陌生人；试用到期按 §10 迁移。

---

## 12. 附录：完整 Gradle 配置

位置：`android/`（用 Android Studio 打开这个目录，不是仓库根目录）。以下为 0.6.3 出包时实际使用的全部 Gradle 配置原文。

### 12.1 `android/settings.gradle.kts`

```kotlin
pluginManagement {
    repositories {
        // 国内镜像优先（dl.google.com 的大文件在本机会被重置），官方仓库作为兜底
        maven { url = java.net.URI("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { url = java.net.URI("https://maven.aliyun.com/repository/google") }
        maven { url = java.net.URI("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven { url = java.net.URI("https://maven.aliyun.com/repository/google") }
        maven { url = java.net.URI("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
    }
}

rootProject.name = "DatongHuolong"
include(":app")
```

### 12.2 `android/build.gradle.kts`（根）

```kotlin
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
```

### 12.3 `android/gradle.properties`

```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

### 12.4 `android/app/build.gradle.kts`

```kotlin
import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 发布版签名：android/keystore.properties（不进版本库，模板见 docs/deploy.md「APK 打包与签名」）
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        FileInputStream(keystorePropsFile).use { load(it) }
    }
}

android {
    namespace = "com.datong.huolong"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.datong.huolong"
        minSdk = 24
        targetSdk = 35
        versionCode = 11
        versionName = "0.6.3"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            // 仅 debug 包允许 ws:// 明文，用于内网/模拟器调试
            manifestPlaceholders["usesCleartextTraffic"] = "true"
        }
        release {
            isMinifyEnabled = false
            // 发布包禁止明文：只能 wss://（自签证书 + 证书指纹，或正规 CA 证书）
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // 纯 Kotlin 单测（HandRulesTest）：手牌排序 / 本地提示文案口径
    testImplementation("junit:junit:4.13.2")
    // TlsPinTest：用本地 HTTPS+WS 服务器验证 CertificatePinner（指纹对上/对不上/换证书/没填指纹）
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
```

### 12.5 `android/gradle/wrapper/gradle-wrapper.properties`

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.9-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

### 12.6 签名说明（`android/keystore.properties` 模板与要点）

- 模板（文件不进版本库；当前本机已有一份可用的，**务必离线备份 + 保密**）：
  ```properties
  storeFile=keystore/huolong-release.jks
  storePassword=<你的 keystore 密码>
  keyAlias=<你的 alias>
  keyPassword=<你的 key 密码>
  ```
- `storeFile` 相对 `android/` 解析；四项缺一不可，文件不存在或密码错时 `assembleRelease` 会失败或打出未签名包。
- 证书 DN：`CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`；证书 SHA-256：`0affe200c84353d764c2de6aad93c69613f6ad08d4a08cad9b924fafbe638444`。
- 丢了 keystore/密码 → 以后的新包签名不同，已装用户只能卸载重装（数据不保留，反正手牌不落盘）。
- 打包命令、`apksigner verify` / `aapt dump badging` / SHA256 校验见 §6.3；0.6.3 结果应为 7,062,086 字节、`versionCode 11 / versionName 0.6.3`、SHA256 `564E31556011D54D8F10E21DDF8204EE20ED69649957239D592F0F6F146DA9E8`。
- 出包全流程：`testDebugUnitTest assembleRelease`（26 个单测全过）→ 复制 `app/build/outputs/apk/release/app-release.apk` → `dist/datong-huolong-0.6.3-release.apk` → 校验 → 只私下发给牌友。
