# 大同攉龙 Android 客户端（阶段 6 + 0.24.0）

> **0.24.0（2026-12-28）三套 UI 优化方案主题化 + 登录修复 + 4 人实时连麦 + 10 个公共房间**——① **三套主题自由切换**：`wood` 晋北牌室·木案手作（默认）/ `paper` 大同古城·纸本明信片 / `lamp` 灯下牌局·高对比大字；`ui/Theme.kt`、`ui/TableSkin.kt`、`ui/Common.kt` 扩展色板与牌桌背景，`ui/ThemePickerDialog.kt` 加「方案一/二/三」徽章与即时预览，大厅「主题」与牌桌菜单「换主题」均可切换并持久化，旧主题 id 自动归一；② **服务器登录修复**：`GameStore.kt` 每连接一次遇到 `ERR_SESSION` 清掉旧 token 并在同连接立即重发无 token `hello`，切地址/PIN 预清 token，解决卡 `CONNECTING` 至 11 秒超时；③ **4 人实时连麦（保留按住说话）**：新增 `ui/LiveVoice.kt`（8kHz PCM16、640B/40ms），协议 `voice.live.join/leave/frame` 与 `room.state.liveSeats`；`RoomScreen.kt` 增 `LiveVoiceBar`、座位卡「连麦」徽章；`GameTableScreen.kt` 增连麦开关/静音/状态与权限 launcher，按住说话时自动暂停连麦，设置页/牌桌菜单均可开关；④ **自由联机·10 公共房间**：`pub` 房间列表 `PUBTA…PUBTK`，`LobbyScreen.kt` 新增「自由联机 · 公共牌桌」面板（3 秒轮询、空闲桌一键加入、竖屏 2 列/宽屏 5 列）；`RoomScreen.kt` 公共房显示「自由联机·房号」、隐藏解散、免密邀请；⑤ 版本 `versionCode 39 / versionName 0.24.0 / CLIENT_VERSION=android-0.24.0`；Android 单测 **116/116**、`gradle --offline testDebugUnitTest assembleRelease` 成功；APK `dist/datong-huolong-0.24.0-release.apk`（16,627,674 字节，SHA-256 `A4DCEE4BC53E33AE943FBCF5D6AA9F257E512027068DA63E9A279FA956EACFE3`，v2 签名通过），配套服务端 `0.14.1`（阿里云 `wss://123.57.244.99:8080`），详录见 `docs/08-0.24.0与0.14.1交付记录.md`。备注：本版完成编译、单测、Release 构建与公网探针，未真机点验连麦/主题观感。
>
> **0.23.0（2026-12-28）UI 复核修复 + 局内语音对话 + 默认服务器迁移阿里云**——① **弹窗/设置显示不全修复**：`TableInfoDialog` 改 `internal` + `DialogProperties(usePlatformDefaultWidth=false, decorFitsSystemWindows=false)` + 内容层 `safeDrawing` 单次安全区；`BoxWithConstraints` 按当前 `maxHeight` 计算滚动区（默认上限从 300dp 提到 480dp，矮屏收紧到至少 72dp），滚动时底部显示「↕ 上下滑动查看全部」，标题与「关闭」不被挤出，Surface 高度限制 `heightIn(max=maxHeight)`；`ThemePickerDialog` / `GameMenuDialog` / `ChatDialog` 同样加 `BoxWithConstraints` + 整列/主题列表滚动；`RulesDialog` 全文重写复用 `TableInfoDialog(title="攉龙规则速查 · …", contentMaxHeight=520dp, maxDialogWidth=520dp)`；`SettingsToggleRow` 最小高度 40dp，`SettingsChoiceRow` 胶囊加高并改用主题 `Primary/Panel` token；② **局内语音（按住说话，默认关）**：`AndroidManifest.xml` 增加 `RECORD_AUDIO`；新增 `ui/VoiceChat.kt`（`VoiceChatRecorder` 录 AMR-NB 8kHz/12.2kbps、≤10s，`VoiceChatPlayer` 校验 `#!AMR\n` 后播放并清理缓存）；`Prefs.voiceChatEnabled`（默认 false）；`GameStore` 新增 `setVoiceChatEnabled/sendVoice/postNotice` 与 `lastVoice`，处理 `game.voice`（只接受他人、mime/data 非空、voiceChatEnabled 时更新 lastVoice 并 log，不落库）；`GameTableScreen` 操作条最前加 36dp 圆形「语音」键（按住显示「松开」），顶部录音/播放状态浮层，首次开启申请录音权限，关闭开关清理播放器/录音器且不补播旧语音；设置页与「更多」菜单都可开关；`TableCompact.CompactHandDock` / `ActionBar` 加 `voiceBar` 参数；③ **阿里云默认配置**：`Prefs.DEFAULT_URL="wss://123.57.244.99:8080"`、`DEFAULT_PIN="sha256/S8MvuAjgQ9PDVIshIgui590rxe49u3nDFDeu/iKJBzY="`，`RoomScreen.buildInviteText` 兜底地址同步；`Protocol.CLIENT_VERSION=android-0.23.0`；④ 版本 `versionCode 38 / versionName 0.23.0`；Android 单测 **116/116** 通过；`gradle --offline testDebugUnitTest assembleRelease` 成功；APK `dist/datong-huolong-0.23.0-release.apk`（16,594,906 字节，SHA-256 `6A31D154A630EC478286A291B86E9AA776B4BAE83337FD1DB44CC02E4CA1800F`，v2 签名通过，签名证书同旧版），配套服务端 `0.13.0`（`game.voice` 转发，帧上限 64KB），详录见 `docs/07-阿里云ECS部署记录-0.13.0.md` 与 `docs/UI复核与优化方案-0.23.md`。备注：本版完成单测、Release 构建与静态审计，未在真机/模拟器上点验；若旧版连接页保存过旧服务器地址/指纹，请在连接页点「填入测试服」或清空后确认指向新地址。
>
> **0.22.0（2026-12-28）UI 改进方案落地：默认 A「墨玉鎏金」+ 大厅「主题」即时切换 B「大同灯会」/ C「云冈石青」**——① **主题引擎**：`Theme.kt` 从静态墨绿调色板升级为 Snapshot state 动态调色板 `HuolongPalette`（保留旧字段名 + 新增背景/面板/按钮语义/牌桌文字/牌面等 token），`HuolongScheme` 下三套色板 `MoJingScheme`（墨绿 #071A15/#0B231C + 黄铜金 #E6B85C + 朱砂 #B8453B）、`DengHuiScheme`（夜色 #0A141C/#101C24 + 琥珀金 #F2A93B + 朱砂 #C83E33）、`ShiQingScheme`（宣纸浅色 #E9E0CF/#F3EDE0 + 石青 #2E5D6B + 赭金 #C79A4F，深色 HUD 面板保证可读）；`HuolongRoot` 根组合阶段同步 `bind`，切换主题不重建页面，弹窗/输入状态保留；② **三套背景与牌桌**：`TableBackdrop` 按画风分别绘制 A 墨绿菱格+金框 / B 夜色灯影+城楼剪影 / C 宣纸纤维+云冈山形线稿；`TableSkin` 三套牌桌背景 + `CardViews` 牌面纸张/描边/墨色接入主题 token；③ **大厅重做**：`LobbyScreen.kt` 去掉「框套框」，改为「龙」印章品牌区 + 入口条（战绩 / 主题·当前主题名 / 规则 / 横竖屏 / 断开）+ 昵称条 + 创建/加入双入口卡 + 公告 + 战绩弹窗；④ **主题选择器**：新增 `ThemePickerDialog.kt`，三张主题卡带实时迷你牌桌预览 + 色板圆点 + 使用中角标，点选即时预览切换、底部「完成」关闭；三套主题全部开放，旧存档 `classic/loess/greatwall/apricot` 统一归一化为 `mojing`；⑤ **全屏主题适配**：`GameTableScreen.kt`（顶栏/按钮语义 PillKind.Action/手牌信息/轮次牌/中央状态/吐司/菜单/弹窗/结算，紧凑横屏续局面板统一套深色主题面板）、`TableCompact.kt`、`RoomScreen.kt`（标题/玩法切换胶囊/房间信息条/座位卡/邀请弹窗）、`ConnectScreen.kt`（品牌区/输入框配色）、`CardCounterView.kt`、`RulesDialog.kt`、`Common.kt`（错误码中文化 `friendlyNoticeText`、`SecondaryButton`、NoticeBar/按钮/横竖屏切换）；⑥ 版本 `versionCode 37 / versionName 0.22.0 / CLIENT_VERSION=android-0.22.0`；纯客户端改动，服务端无需升级；Android 单测 **116/116** 通过；`gradle --offline testDebugUnitTest assembleRelease` 成功；APK `dist/datong-huolong-0.22.0-release.apk`（16,578,486 字节，SHA-256 `74B9774E766DA3E3EFE2F41C7FC469E9600ACF040B01F3ED97C2C15EBB2755C0`，versionCode 37 / versionName 0.22.0，`apksigner verify` 通过，证书 SHA-256 `0affe2…38444` 同旧版）。备注：本机无模拟器/真机在线，本轮完成编译、单测、Release 构建与静态配色审计，未做实机截图点验；三套主题切换效果请在真机大厅「主题」里点选确认，如有具体可读性/间距问题可继续按截图微调。
>
> **0.21.1（2026-12-23）横屏记牌器显示修复 + 大同话语音包按抖音真实方言参考重制**——① **横屏记牌器显示不全修复**：根因是 `targetSdk 35` 强制 edge-to-edge 后，自绘 `Dialog(usePlatformDefaultWidth=false)` 是独立窗口，不继承主界面的 `safeDrawingPadding()`，横屏时标题 / 关闭按钮 / 底部被状态栏、挖孔、导航条遮挡，且 0.21.0 加入 AI 区后 450dp 单栏在横屏要滚很长；另横屏牌桌左上角 `CounterStrip` 15 格单行在窄宽 / 大字号下会超宽被裁。`GameTableScreen.kt`：`TableInfoDialog` 新增 `maxDialogWidth: Dp = 450.dp` 参数，外层 `BoxWithConstraints` 加 `.windowInsetsPadding(WindowInsets.safeDrawing)`（标题 `maxLines=1`），记牌器弹窗传 `780.dp`，`GameMenuDialog` / `ChatDialog` 同步加 insets；`CardCounterView.kt` 整文件重写为自适应双栏：`BoxWithConstraints` 下 `maxWidth >= 520.dp` 时左栏紧凑网格（行高 17dp、行距 1.5dp、权重 0.9）、右栏竖排「统计 / 记牌要点 / AI 算牌 / 脚注」（权重 1.1），窄屏保持原单栏（行高 20dp）；`TableSkin.kt`：`CounterStrip` 单行分支改 `FlowRow(maxItemsInEachRow = 15)`，超宽自动折行不再裁切；② **大同话语音包（dm/df，57×2 条）按真实大同方言重制**：新增 `scripts/collect-dialect-refs.py`（解析抖音分享页 `_ROUTER_DATA` 取无水印地址 → curl 下载 → ffmpeg 抽 24k 单声道 → 纯标准库能量法找语音段），采集 7 条抖音大同方言视频、用 `mediakit-cli video asr-subtitles` 带说话人 / 时间戳转写筛选，裁出男声参考（抖音「东尼和幺鸡」大同本地牌友）与女声参考（本地大姐）片段；用 `audio_to_audio_plus` 以这两段真实大同话为「口音 / 声调 / 入声短促」参考逐句重生成 dm（四十来岁大同本地男人）与 df（四十多岁大同本地女人）全部 57 条，台词沿用 `voice-lines.json` 不改文字；`scripts/fetch-voice-v2.py` 下载 114 条并体检（44.1k 立体声 16bit），`scripts/trim-voice.py` 去掉 `soundfile` 依赖（纯 `wave` + numpy：窗函数 sinc 低通 + 线性插值 44.1k→24k，裁静音 / 只压 >0.55s 长停顿 / 轻牌桌混响 / RMS 0.135 归一 / 软限幅 / 淡入淡出），新增 `_voice_v2/raw` 为 dm/df 最高优先级来源，输出 `assets/voice/{dm,df}/*.wav` 24kHz 单声道 16bit 共 114 条（dm 平均 0.85s、df 平均 0.86s）；旧 0.21.0 资产备份在 `scripts/_voice_backup_0.21.0/`；设置页语音说明文案同步改为 0.21.1 大同话语音说明；参考片段仅学习口音腔调、不复刻原句内容；③ 版本 `versionCode 36 / versionName 0.21.1 / CLIENT_VERSION=android-0.21.1`；Android 单测 **116/116** 通过；`gradle --offline testDebugUnitTest assembleRelease` 成功；APK `dist/datong-huolong-0.21.1-release.apk`（16,545,718 字节，SHA-256 `9555F3789E9932FEC259460F311D0FCE605A31FB603BD8BBD0A01A3F26F345CA`，versionCode 36 / versionName 0.21.1，`apksigner verify` 通过，证书 SHA-256 `0affe2…38444` 同旧版），APK 内 `assets/voice/` 228 条语音 CRC 与本地资产一致；兼容服务端 `0.12.1`（纯客户端改动）。备注：本机无模拟器 / 真机连接，横屏布局改动未做实机截图点验；语音未做人工听测，仅做格式 / 时长 / RMS / 基频 / 谱质心体检与 ASR 回识（识别文本与台词基本吻合），如需进一步校正口音请实机试听后反馈具体哪条不对味。
>
> **0.21.0（2026-12-23）参考成熟棋牌：牌型判断 / 智能提示 AI / 记牌器 AI 算牌 / 牌桌信息可视化**——① **牌型判断（对照服务端 `trick.ts` / `trump.ts` 口径）**：`HandRules.kt` 新增 `trumpValue / TrickKey / trickKeyOf / beatsTrickKey`（主牌 7 大类 ×100 + 主花色牌点数细分；tier 2 主牌 > tier 1 首家花色副牌，同级同值先出者大）与 `analyzeSelection(...)`：选牌即给出 `legal + 牌型 + 压牌关系（首家可出 / 压过桌面 / 毙过桌面 / 压不过 / 垫牌不参与比大小 / 不合规）+ 分牌分`；② **智能提示（学欢乐斗地主 / 升级类提示逻辑）**：`smartHints(...) + HintContext(mySeat / winnerSeat / winningCards / tablePoints / handCounts)` 在 `suggestPlays` 全部合法候选里按局势重排并封顶 16 条——首家按「省牌 + 不拆对子/三张」；队友领先先给「给队友垫 X 分 / 跟小牌」、抢队友的牌排最后；对手领先先给代价最小的压牌（「压过桌面 / 毙住桌面」），桌面分越多越舍得用主牌毙，再给垫小牌；`GameTableScreen.kt` 提示按钮改用 `smartHints`，提示条显示「提示 i/N · 对子 · 压过桌面」；③ **记牌器 AI 算牌**：新增 `data/CounterAI.kt`（`analyze → CounterAIInsight`）——四门暗牌分布 `suitSecrets`（外面还藏着多少分/张）、`unseenTrumps` 外面主牌总数、`threats` 威胁大牌（大王/小王/级牌/2/A 剩余）、`handShape`（主牌/分牌/对子/三张/单张/断门/各门张数）、2~4 条 `tips`（残局盯人→断门毙牌→首推哪门→大牌威胁）与 `beatRisk / safetyPercent`（超几何近似的被压概率，口径对齐服务端 `autoplay.ts estimateBeatRisk`）；`CardCounterView.kt` 弹窗改名「记牌器 · AI 算牌」，网格下新增「AI 算牌」卡片（四门暗牌分/张、外面主牌数、手牌结构、威胁条、建议列表；轮到我首家出牌时追加「建议首出 ♠4（单张 · 首家 · 安全度 76%）」）；④ **牌桌界面**：`TrickRow` 领先方对子/三张在「大」标下方挂金色牌型标（学欢乐斗地主出牌牌型提示）；`HandInfoRow` 增「分P」手牌分牌分，选牌后把原「跟牌 chip」替换为即时判断 chip（金=压过/毙过、灰=压不过/垫牌、琥珀=不合规），横竖屏操作条状态文字同步显示「已选 N 张 · 对子 · 压过桌面」；⑤ 版本 `versionCode 35 / versionName 0.21.0 / CLIENT_VERSION=android-0.21.0`；Android 单测 **116/116**（新增 `CounterAITest` 9 条 + `HandRulesTest` 8 条：主牌值序 / 牌型比较 / 选牌判断 / 队友垫分 / 不反压队友 / 最省压牌 / 桌面分决定毙牌 / 首家不拆对 / 提示封顶）；`gradle --offline testDebugUnitTest assembleRelease` 成功；APK `dist/datong-huolong-0.21.0-release.apk`（17,312,518 字节，SHA-256 `F2613BB89D81FAA21E819D83DA14D5F44A513AB29631F6647CF4B2283DD2148F`，versionCode 35 / versionName 0.21.0，`apksigner verify` 通过，证书同旧版），兼容服务端 `0.12.1`（本版纯客户端改动，服务端无需升级）。备注：未新起模拟器实机点验，布局由单测与 Compose 顺序布局保证。
> **0.20.2（2026-12-20）界面修复：记牌器 / 横屏轮次牌 / 房间左侧座位名字重叠**——① **记牌器**：`CardCounter.kt` 新增 `counterLevelLabel(level)`（级牌行与顶栏/记牌条直接显示「级4 / 级10 / 级J」，不再只写笼统「级」）；`CardCounterView.kt` 网格重排：行高由固定 14dp 改为 `heightIn(min=20.dp)` 自适应、明确 `lineHeight/maxLines/softWrap=false`，标签列加宽到 42dp、数字格 36dp×20dp，点数/级牌/数字不再裁切或上下叠字；`StatTile/KeyChip` 同步加行高与 `heightIn`；`TableInfoDialog` 用 `BoxWithConstraints` 按当前可视高度收紧滚动区（`maxHeight - 82dp`），横屏矮屏可完整滚动查看；② **横屏「第 N 轮」与记牌条重叠**：`TableBox`（H/HL）与 `CompactTableBox`（HC）不再用各自固定 top padding，改为把 `CounterStrip` 与 `RoundPlaque` 放进左上同一个 `Column` 顺序竖排（间距 H/HL 5dp、HC 3dp），字体放大时轮次牌自动顺延；`TableLayoutSpec` 更新 `roundPlaqueTop`（H 38 / HC 27）、`counterStripTopDp/counterStripHeightDp`，`counterStripWidthDp` 计入「级X」字宽，并新增「轮次牌必须在记牌条下方留 ≥3dp」单测；③ **房间左侧房主/机器人名字两排重叠**：`RoomScreen.kt` 座位区每排两卡改为 `Row(height(IntrinsicSize.Min))` + `SeatCard.fillMaxHeight()` 等高，排间距 6→8dp；`SeatCard` 内容 `fillMaxWidth + heightIn(min=56dp)`，昵称行 `heightIn(min=20dp)`、昵称 `lineHeight=17sp + softWrap=false`，状态行单行省略并加 2dp 行距；`MiniBadge`/移出按钮显式行高；游戏内 `SeatTile` 与紧凑横屏 `CompactSeatSide` 昵称/角色也补 `softWrap=false`、居中与 1dp 行距。版本 `versionCode 34 / versionName 0.20.2 / CLIENT_VERSION=android-0.20.2`；`gradle --offline testDebugUnitTest assembleRelease` 成功（单测 **99/99**，新增 1 条横屏轮次牌/记牌条间距用例；更新 `CounterStripTest` 级牌格标签为「级5/级K/级7」）；APK `dist/datong-huolong-0.20.2-release.apk`（17,296,134 字节，SHA-256 `A1A95B51B22A691A784E418200EE088C80A4B6D8212343C7FB36F396E0FD4FD1`，versionCode 34 / versionName 0.20.2，`apksigner verify` 通过，证书同旧版），兼容服务端 `0.12.1`。备注：本版未新起模拟器实机点验，布局由单测与 Compose 顺序布局保证。
> **0.20.1（2026-12-20）修复打 3 没点全扣仍开局**（配合服务端 `0.12.1`、configVersion 1.6.1）——用户反馈房主第一局拿 3 个大王、没点扣王还能进入出牌。服务端改为在线真人未点「全扣」不代扣、不开局，只顺延扣王窗口；客户端 `GameStore.kt` 收到 `game.zhaixingWindow(extended=true)` 且仍在 KOUWANG 时只更新 `windowDeadline`，不复位已表态玩家的 `zhaixingSubmitted/zhaixingSubmittedCount`，并记录「还须扣王才能开始出牌」；`GameTableScreen.kt` 打 3 扣王提示改为「必须扣全部 N 张大王才能开始出牌（已选 X 张，超时不会代扣）」与「已选全 N 张，点『全扣』后才能开始出牌」；`RulesDialog.kt` 同步为在线超时不代扣、只有托管/离线才自动扣。版本 `versionCode 33 / versionName 0.20.1 / CLIENT_VERSION=android-0.20.1`；`gradle --offline testDebugUnitTest assembleRelease` 成功（单测 98/98）；APK `dist/datong-huolong-0.20.1-release.apk`（17,279,750 字节，SHA-256 `993AA26FC1F876FF9D355E2D73920AE5BC738232825184E373BD53E73B22E524`，versionCode 33 / versionName 0.20.1，`apksigner verify` 通过，证书同旧版），兼容服务端 `0.12.1`。备注：未新起模拟器实机点验。
> **0.20.0（2026-12-20）**：速升规则修订 + 房主自选玩法（配合服务端 `0.12.0`、`rules.config.json` configVersion 1.6.0、规则冻结文档 v1.6 §9.1）——① **房主自选原规则 / 速升规则**：`RoomState.ruleMode`（`standard|fast`，默认 `fast`）与 `fastLevel` 布尔便捷属性；`Protocol.kt` 新增 `ROOM_RULE_MODE="room.ruleMode"`，`GameStore.setRuleMode(mode)` 上行；`RoomScreen.kt` 增加玩法选择条，房主在等待页/整场结束后可点「原规则 / 速升规则」切换，非房主只读，开局后禁用；② **规则文案同步**：`RulesDialog.kt` 增加 `fastLevel` 参数（标题按玩法显示「原规则 / 速升规则」），原规则不展示速升条目并说明不强制扣王、无回退/直达；速升规则更新为打 3 三王入底直接升 J（3→J，升 8 级、积分 ±80）、打 J/A 被级牌抠底须闲家 ≥120 才回退（<120 不触发）、打 J/A 底牌 3 王且闲家 ≥120 抠底 → 闲家直接升 J；`HandRules.kt` 埋底提示改为 3→J；`GameTableScreen.kt` 打 3 结算说明按 `room.fastLevel` 显示「速升规则下打 3 必扣 3 大王 → 3 王入底赢方直接升 J（3→J）」或「原规则下底牌 3 王 +9 级（3→Q）」；③ 版本 `versionCode 32 / versionName 0.20.0 / CLIENT_VERSION=android-0.20.0`。`gradle --offline testDebugUnitTest assembleRelease` 构建成功（`HandRulesTest` 补充 3→J 提示与原规则不限制分牌断言，单测仍 98/98）；`aapt2 dump badging` 确认包名 `com.datong.huolong`、versionCode 32 / versionName 0.20.0，`apksigner verify` 通过（签名证书同旧版）；APK `dist/datong-huolong-0.20.0-release.apk`（17,279,750 字节，SHA-256 `9EA27CE30A41B30DE5FAF53096B506C814E5DF23C0C6874A2EE0AB3893E428F4`），兼容服务端 `0.12.0`。备注：本版未新起模拟器实机点验，UI 与协议由编译、单测及服务端测试覆盖。
> **0.19.0（2026-12-20）**：新增「速升规则」（配合服务端 `0.11.0`、`rules.config.json` configVersion 1.5.0、规则冻结文档 v1.5 §9.1）——① **打 3 必扣 3 个大王**：埋底 6 张最多埋 3 张分牌（`HandRules.buryBlockReason/buryWarning` 增加 `level` 参数校验并提示 3 王入底 +9 级 3→Q），扣王阶段持大王者必须选满全部大王、隐藏「不扣」、按钮改「全扣 N 张」，无大王者提示「打3速升：你没有大王，跳过即可」；② **打 J 被闲家 J 抠底 → 庄家继续坐庄、庄家级别回 3；打 A 被闲家 A 抠底 → 庄家继续坐庄、级别回 J**：`data/Model.kt` 新增 `LevelRollback(team, from, to, card)` 与 `Settlement.rollback`，`data/GameStore.kt` 解析 `game.settled.upgrade.rollback` 并输出日志/战绩「速升回退：庄家回 X」，`GameTableScreen.kt` 结算统计、徽章、头部与横屏说明区显示「速升回退 · 庄家继续坐庄 · 级别回X（X 被X抠底）」，`RulesDialog.kt` 流程页新增「速升规则（打3 / 打J / 打A）」、结算规则页新增「速升回退（J / A）」并更新机器人说明；③ 版本 `versionCode 31 / versionName 0.19.0 / CLIENT_VERSION=android-0.19.0`。Android 单测 **98/98**（12 类；`HandRulesTest` 新增打 3 埋底 3/4 张分牌与扣王选 1/2 张断言），`gradle --offline testDebugUnitTest assembleRelease` 构建成功；APK `dist/datong-huolong-0.19.0-release.apk`（versionCode 31，17,279,750 字节，SHA256 `A8632273BE298AA886097447F4D3EC50A6C5DA8E1E6ED8362B886F5634742BDB`，签名证书同旧版），兼容服务端 `0.11.0`。
> **0.17.0（2026-12-17）**：参照欢乐斗地主 / 同城游攉龙落地已确认的《大同攉龙-横竖屏布局优化方案》（`docs/大同攉龙-横竖屏布局优化方案-20261217.md`）——① 新增 `ui/TableLayoutSpec.kt` 统一分档与尺寸：`TableBucket { V, VS, H, HC, HL }`（`landscape = w > h*1.12`；横屏高<500→HC；横屏宽≥1000且高≥600→HL；其余横屏 H；竖屏宽<380或高<720→VS；否则 V），每档统一 `TableMetrics`（牌桌高度、座位/出牌/轮次牌/记牌条/操作条/手牌尺寸与安全留白）并由 `tableZones` 做不重叠断言；② 修遮挡与跳动：竖屏 V/VS 记牌条移到牌桌外独立横带（不再压对家座位），轮次牌固定在左上记牌条下方，自己出牌上移到铭牌上方（V 84dp / VS 78dp），横屏贴桌底；操作条改 `BoxWithConstraints`+固定槽位——竖屏 PLAYING 固定 84dp 两行（首行倒计时/状态，次行右对齐固定三槽 提示/清除/出牌，「清除」未选牌时灰显不消失），横屏/HC 单行固定三槽，非自己回合/托管时槽位保留不跳；③ 精简顶栏 `GameTopBar`：V/VS 36dp 主行 + 24dp 比分行（房间/级别/闲家/主+级 4 枚 InfoChip，无横滚），H/HL 32dp 单行，HC 26dp 单行，删除独立「庄」「级牌」胶囊；修 `trumpSuit==null` 时主花色文案「主 未定·级N」（原误显示「主 一未定」）；④ 常驻最新日志行改为 `LogToast`（牌桌内最新一条日志显示约 2.2 秒后消失）；⑤ 手牌 `HandLayout` 新增 `twoRowMaxCardW`：V 46/60/56 gap3 fan0.12、VS 42/54/52、H/HL 50/66/62 gap3 fan0.07、HC 34/42/38 gap2 fan0.08；`HandGrid`/`CompactHandGrid` 按当前档位取尺寸；⑥ 重排 `SettlementPanel`：V/VS 居中限宽（约 520dp）单列卡（2 列×5 行统计网格 + 底牌行 + 准备区），H/HL 两栏（左 38% 底牌/说明，右 62% 两列×5 行统计网格 + 底部固定准备区），HC 紧凑摘要卡（关键统计格 + 底牌行）+ 面板下方固定 `SettlementReadyBlock(dense=true)`；⑦ 实机回归修两处：HC `sidePlayInset` 62→72dp（727×409dp 下左右家出牌不再压 58dp 侧座位竖牌，补单测断言），顶栏未定主文案修正；版本号 versionCode 29 / versionName 0.17.0 / `CLIENT_VERSION=android-0.17.0`。Android 单测 **92/92**（11 类；新增 `TableLayoutSpecTest` 9 条 + `HandLayoutTest` 两行封顶等 3 条）；Androidbox Main 实测 V 720×1280dp、VS 360×640dp（亮主「主 未定·级3」+扣王 39 张两行不裁切）、HL 1280×720dp、HC 727×409dp 出牌与结算，截图 `docs/screens/v170/`（11 张 + report.json）。APK `dist/datong-huolong-0.17.0-release.apk`（versionCode 29，17,333,298 字节，SHA256 `BD95F5B5134FDD7C836AF795A3ABA9DADF2859F63590ADDAAD01A465458B949D`），兼容服务端 `0.9.0`（本次服务端未改）。

> **0.16.1（2026-12-17）**：在 0.16.0 基础上，把 `dm/df` 两套大同话语音改用本地技能 `seed-audio`（`text_to_audio_plus` 文生音频 + `audio_to_audio_plus` 参考音频定音色）按晋语大包片大同城里口音重生成各 57 条（男中年粗厚豪爽 / 中年女声亮堂爽利），重写 `scripts/trim-voice.py` 做语音岛去噪与停顿压缩并转 24kHz 单声道 16bit，来源短链留档 `scripts/_a2a_urls.json`；`gen-voice-tts.py` 默认只重生成 `cm,cf` 避免误覆盖；版本号 versionCode 28 / versionName 0.16.1 / `CLIENT_VERSION=android-0.16.1`。Android 单测 80/80，Androidbox Main 房 VJVD6T 实测连打 4 局（20s 兜底自动续局、房主「自动续局 · 开」约 12s 自动进第 4 局）。APK `dist/datong-huolong-0.16.1-release.apk`（versionCode 28，17,300,530 字节，SHA256 `60B76BAEC6439FD7872E6E752B173025BF5B39468F6309C9AE379D200DF39CFC`），兼容服务端 `0.9.0`。

> **0.16.0（2026-12-17）**：① **续局不卡结算页（方案二为主 + 房主可开自动续局开关）**：配合服务端 `datong-huolong-server:0.9.0`，结算 SETTLING 20s 内未准备者自动准备 + 20s 兜底自动开下一局，房主可点「自动续局 · 开/关」胶囊（`ROOM_AUTO_NEXT="room.autoNext"`）开启约 12s 自动进下一局；`RoomState` 新增 `autoNext / readyDeadline / autoNextDeadline`；`GameStore` 增 `serverClockOffsetMs`、`scheduleSettlementSync(roundNo)`（SETTLING 缺结算时 700ms 后 `room.sync`）、`onSettled` 同局去重、`setAutoNext`；`SettlementPanel` 缺结算时显示「正在同步本局结算（断线重进也会自动补上）」；`SettlementReadyBlock` 250ms 刷新倒计时并按 autoNext/已准备切换文案；`VoiceSpeaker` 加 BGM ducking（播报时 BGM 0.55→0.24，0.9~1.8s 后恢复）；② **台词与语音**：`scripts/voice-lines.json` 57 键按抖音攉龙口语重写，四套 `assets/voice/{cm,cf,dm,df}` 升 24kHz 单声道 16bit（edge-tts 普通话四套过渡包，dm/df 随后在 0.16.1 由 seed-audio 重生成）；③ versionCode 27 / versionName 0.16.0 / `CLIENT_VERSION=android-0.16.0`。

> **0.15.0（2026-12-17）**：① **「云中四景」大同文旅扑克牌重设计**（用户反馈牌面不够美观且有重叠；参考 `doubao-creative-design`，纯 Compose Canvas 矢量、不增位图）：`ui/DatongArt.kt` 重写 + `ui/CardViews.kt` 版式重排——♠ 云冈石窟（墨青 #1C463F/#3C7A6E/#E4F1EC）、♥ 悬空寺（朱砂 #B0352C/#D56A50/#FBE7DE）、♦ 九龙壁（琥珀 #A65E18/#D3963E/#FBEBCF）、♣ 大同古城（松绿 #26593F/#4C8A64/#E4F0E5）；大王=云冈大佛（朱红漆底金身）、小王=悬空寺（墨青漆底）；手牌=左上大点数+花色、右上「主」金标、中央拱形画窗（双金/银环 + 淡彩底 + 重绘地标插画：云冈大佛剪影 / 悬空寺双模式 / 深琥珀亮金龙九龙壁 / 古城墙雁塔）、底部居中名章「云冈/悬空/九龙/古城」+ 菱形金饰；王卡「云冈石窟/悬空寺」名章从标题列移到画窗下方居中（不再压金/白环、不被右缘裁切）；② **轮次牌移出中央并全量改「轮」**：`RoundPlaque` 出牌阶段改贴左上角（记牌条下方）金边小牌「第 N 轮 + 闹钟 / 桌面分 · 闲家 x/120 / 上轮 xxx 拿下 +N」，牌桌正中留给四家出的牌；`data/GameStore.kt` 中央日志「第 N 轮 xxx 拿下（+N 分，对方）」、`GameTableScreen.kt`/`TableCompact.kt` 轮次牌与上轮行、`RulesDialog.kt`「最后一轮」、结算「闲家赢下最后一轮 / 庄家方赢下最后一轮」统一为「轮」；③ **出牌区标签全部外挂**（`TrickRow`）：「大」蓝标挂牌左外沿、「庄/闲」身份小标挂牌右外沿（只压牌边 1.6dp）、赢家「+N分」金标挂牌底外沿，不再压住点数或画窗。Android 单测 80/80（10 个测试类）；Androidbox Main 实测 3 局截图 `docs/screens/v150/`（9 张 + report.json）。APK `dist/datong-huolong-0.15.0-release.apk`（versionCode 26，16,104,638 字节，SHA256 `3905AEBD5809EA2FA63F606DD3FF1C4BB4AFCD8215AF9B1FD7AE20691877ABF1`，签名证书 `0affe200…afbe638444` 同旧版），兼容服务端 `0.8.0`。

> **0.14.0（2026-12-17）**：① **牌面去重复、地标成主图**：`CardViews.kt` 重写——非紧凑手牌删中央大花色与右下倒置索引，只留左上角点数+花色；`DatongArt` 线描地标升为牌面主体（0.72×0.56、墨 0.86 + 淡墨月轮/金线细环），底部「云冈/悬空/九龙/古城」小印章；大王=云冈大佛、小王=悬空寺（上半 JOKER+大王/小王+名称，下半烫金剪影）；`MiniCardFace`/`DisplayCardFace` 同步；② **等待房间页重写**（`RoomScreen.kt`）：删 S0/S1 座位号与系统公告列表，对局信息合并一行，顶部房间码可点击复制（6 位随机码好友加入要填，保留），2×2 紧凑座位卡（头像/昵称/房主/我方上家对家下家/状态/移出），两行操作按钮 + 解散房间，一页放下；`GameTableScreen.humanLogText` 去掉日志/结算残留的 `P1(S0)` 改昵称/方位；③ **语音**：`ui/TurnVoiceGate.kt`「轮到你出牌」每局一次，之后仅连续 3 个超时/托管回合再提醒；`announceKey` 出牌全量报牌——杀/溜优先、单张 13 档、对子 12 档、三张沿用流星三张、混合跟牌报「跟上」；`VoiceKeys.ALL` 57 键，`voice-lines.json` 与四套语音（普通话/大同话 × 男/女）各补 26 条共 104 个 WAV；设置弹窗说明更新；④ **布局**：`HandLayout` 加 `fanOverlap`（横 7%/竖 10% 微叠更大牌宽），dense 阈值 0.80（竖屏 37 张不再切角标）；横屏手牌 50~66dp/竖屏 46~64dp、行距 0，横竖屏非结算期都铺全屏 `TableBackdrop`、手牌托盘全程无缝无独立框；`TrickRow` 出牌放大（横屏 44dp/紧凑 30dp/竖屏 30dp），`TableCompact` 对家牌与中央状态错开。Android 单测 80/80（`AnnounceTest` 16、`TurnVoiceGateTest` 4、`HandLayoutTest` +3、`VoicePackAssetsTest` 57 键）；实测截图 `docs/screens/v140/`。APK `dist/datong-huolong-0.14.0-release.apk`（versionCode 25，16,088,254 字节，SHA256 `10F44C63DF1469BE253A8643791BB86C42DF16B12AF4B2B24F056084C109B938`），兼容服务端 `0.8.0`。

> **0.13.0（2026-12-17）**：① **修复「提示」把「出牌」挤出屏幕**：`PillButton` 顶部高光/底部暗线从 wrap-content Box 的 `fillMaxWidth` 改为 `Box(Modifier.matchParentSize())` 内比例定位，胶囊按内容收窄；`ActionBar` 改 `BoxWithConstraints`，竖屏窄屏（<440dp）轮到自己时拆两行（上行「轮到你出牌 + 提示文案」，下行右对齐 清除/提示/出牌），横屏保持单行；② **横屏一体化去框（学欢乐斗地主）**：`ui/TableSkin.kt` 新增 `TableBackdrop` 全屏牌桌画布（绒布聚光 + 缎面高光 + 暗角 + `drawJinbeiDusk(bandFraction)` 晋北黄昏 + 菱格暗纹 + 中央回纹双环 + 整屏金线内框/四角回纹）；`TableBox/CompactTableBox` 加 `transparent`、`HandDock/CompactHandDock` 加 `seamless`、`HandGrid` 加 `denseRows`、`ActionBar` 加 `slim`——横屏手牌（39 张 19+20 两行、21 张单行居中）、操作条、信息行直接浮在同一张牌桌背景上，不再单独成框；竖屏保留托盘；③ **扑克牌大同文旅重制**：新增 `ui/DatongArt.kt`（♠云冈石窟 / ♥悬空寺 / ♦九龙壁 / ♣大同古城 + 纯矢量地标绘制），手牌加内圈细金框 + 中央地标暗纹 + 底部小印章（云冈/悬空/九龙/古城），大王/小王改烫金地标剪影（云冈大佛 / 悬空寺）并标地名，Mini/Display 同步加暗纹；④ **大同话语音重录**：`scripts/voice-lines.json` 文案改「啦/嘞/哇」等大同语气词，按晋语大包片大同口音重生成 `assets/voice/dm|df` 各 31 条 16k 单声道 WAV（普通话 cm/cf 未动），`VoiceCoach.dialectize()` 同步；设置弹窗说明精简两行并注明 0.13.0 重录；口音（普通话/大同话）× 音色（男声/女声）四套自由组合试听。Android 单测 68/68（新增 `VoicePackAssetsTest` 3 条）；实测截图 `docs/screens/v130/`。APK `dist/datong-huolong-0.13.0-release.apk`（versionCode 24，13,255,542 字节，SHA256 `B37E460664707EA683AF6DEA16A81BED833E22BE9B85C6ADC866149DF1C9B332`），兼容服务端 `0.8.0`。

> **0.12.0（2026-12-17）**：试玩桌面「欢乐斗地主」学美术/界面（观察 `docs/欢乐斗地主试玩观察-20261217.md`，仅客户端）——① **金色 3D 小闹钟倒计时** `GoldAlarmClock`（`ui/TableSkin.kt`，双铃 + 提手 + 底脚 + 径向渐变表盘，1..5 秒切红面白字）：中央状态条、座位头像角标、紧凑布局全部替换原倒计时胶囊；② **晋北黄昏场景桌** `drawJinbeiDusk`：牌桌上沿 30% 高度画暖霞 + 落日光斑 + 远山 + 古城墙垛口/重檐城楼/六层雁塔剪影（横屏/竖屏/紧凑桌同款）；③ **顶栏记牌条** `CounterStrip` + 纯函数 `counterCells`：贴牌桌左上角半透明格条（大王/小王/级/2/A/K/Q/J/10/9/8/7/6/5/4/3 共 16 格，上排点数下排剩余张数，>0 金色、0 灰显，点一下开完整记牌器弹窗；竖屏 <600dp 自动 8+8 两行避让对家）；④ **庄/闲折角缎带**：`TrickRow` 右上角身份缎带（庄橙金 / 闲天蓝，按 `dealerSeat` 自动传入），「大」标移到左上角、「+X分」固定左下；⑤ **金/蓝立体胶囊按钮**：`PillKind.Blue`（「提示」「清除」改天蓝白字投影），Gold 四段渐变，全部按钮叠顶部高光条 + 底部暗线；⑥ **结算渐变大字**：「我方胜 / 对方胜」26sp 衬线体 + 竖向渐变（胜烫金 / 负红金）+ 投影。Android 单测 65/65（新增 `CounterStripTest` 3 条）；实测截图 `docs/screens/v120/`。APK `dist/datong-huolong-0.12.0-release.apk`（versionCode 23，12,266,986 字节，SHA256 `206B7D1F2479CDE9E831902C05D70C04303D39A5147F613AAD4BDD620D8ABB78`），兼容服务端 `0.8.0`。

> **0.11.0（2026-12-17）**：扑克牌分布、牌面样式与页面占比优化（参考欢乐斗地主/QQ 攉龙，仅客户端）——① **手牌自适应铺满**：新增 `ui/HandLayout.kt`（纯函数 `handLayout`，`HAND_CARD_ASPECT=1.42f`），按可用宽度与牌数算行数、牌宽与步进：少牌单行放大均分（竖屏最大 60dp），两行各自居中，宽度封顶后把余量摊到间距（横屏 56dp + ≤14dp），只有放不下才保持最小牌宽叠压并切紧凑角标牌（步进 < 牌宽×0.86 才 dense）；`HandDock`/`CompactHandDock` 去掉写死的 82/116/152/164dp 高度随牌高自适应；② **出牌区加醒目**：`TrickRow` 新增 `cardW` 按牌宽等比缩放「大/+分」徽标、≥4 张自动叠压 30%；竖屏大牌桌出牌牌宽 28→38dp，四家出牌位置重排（上下家出牌卡不再压座位牌底角、对家避开「抓N」胶囊）；③ **牌面重绘**（`CardViews.kt`）：纯白纸面 + 正红/墨黑，左上大点数花色、居中大花色 + 右下 180° 倒置角标 + 顶部高光、主牌右上金色「主」胶囊（紧凑为左下金条）、王卡红/墨青双色 + JOKER + ★、选中上浮 9dp + 金色外发光 + 金边 + 底部金条，所有字号按牌宽等比缩放；`MiniCardFace` 支持任意宽度缩放，`DisplayCardFace` 同步调色板；④ **托管提示挪到操作条**（「托管中，自动出牌…」+ 金色「取消托管」按钮），手牌只压暗不盖字、点牌面也可取消。Android 单测 62/62（新增 `HandLayoutTest` 11 条）；实测截图 `docs/screens/v110/`。APK `dist/datong-huolong-0.11.0-release.apk`（versionCode 22，12,266,986 字节，SHA256 `40F6721911F83DE77CC8EFEBAB9CA5E61E6DF7308127CEE8F996AD3A96A01A83`），兼容服务端 `0.8.0`。

> **0.10.0（2026-12-17）**：试玩 QQ 游戏「攉龙」学出牌节奏（见 `docs/QQ攉龙试玩观察-20261217.md`）——① **墩停留**：一墩 4 手出完后，四家的牌在桌面多停留 1.5 秒（`ui/TablePacing.kt` 的 `TRICK_LINGER_MS`），保留赢家「大」蓝角标并在赢家牌面挂「+X分」金标（没分不挂）、中央与紧凑状态条的「桌面分」继续显示上一墩的分，下一墩第一手一出立刻让位（解决原来 `game.trickEnd` 后立刻 `game.turn` 导致第 4 张牌一闪即清的问题）；② **「上一轮」一键复盘**：横屏/竖屏/紧凑牌桌右下角新增「↺ 上一轮」小胶囊，一键打开「上一墩复盘」；③ `TrickRow` 入场动效改按（座位+牌面）重放，停留切换不再重弹。Android 单测 51/51（新增 `TablePacingTest` 10 条）。APK `dist/datong-huolong-0.10.0-release.apk`（versionCode 21，12,250,602 字节，SHA256 `A92B3548D644E76BDD5E9AEA1387F18650DA5358E3AAA5DDCEB934157B73AFB5`），兼容服务端 `0.8.0`。

> **0.9.0（2026-12-16）**：① **「轮到你出牌」移出中央**：中央状态条出牌中只显示「第 N 墩 + 倒计时 / 桌面分 · 闲家分」，改在底部手牌托盘操作条左端显示金色呼吸胶囊 `TurnBadge`（≤5 秒变红），自己回合托盘金边 +「出牌」按钮光晕呼吸高亮；② **语音降频**：去掉每墩得分、托管开关、结算长句和逐条跟牌说明；③ **出牌语音**：大王/小王、对2/对大王/对小王、流星X、非主牌首出后跟牌「杀了 / 溜了」（`announceKey` + `AnnounceTest`）；④ **四套内置语音包** `assets/voice/{cm,cf,dm,df}`：普通话/大同话 × 男声/女声，设置里单选即切换并试听（`scripts/gen-voice.ps1` 可重生成）；⑤ 牌桌布局参考欢乐斗地主收紧视觉焦点。APK `dist/datong-huolong-0.9.0-release.apk`（versionCode 20），兼容服务端 `0.8.0`。

> **0.8.0（2026-12-16）**：① **发牌途中亮主**（DECLARE 阶段按边发边长的当前手牌实时判断「亮主/反主」，配合服务端 `datong-huolong-server:0.8.0` 的机器人发牌途中亮主）；② **竖版中央紧凑状态卡** `SlimCenterStatus`（约 48dp 高，标题+倒计时同行，副行「第N墩·桌面分·闲家x/120」/「发牌中 n/39」），竖屏与矮桌横屏统一使用，不再挡对家/上下家出的牌；③ **出牌倒计时 30 秒**（`rules.timers.turnMs=30000`，倒计时显示钳到 30s）；④ **界面再美化**（绒布聚光/斜向缎面高光/暗角/菱形格、回纹双环+12 菱形钉、四角回纹压角、居中水印、手牌 Dock 顶部金色高光、对家剩牌迷你牌背+张数、竖屏自己座位横向铭牌）；⑤ **结算页「准 备」+ 4 家全准备续局**（`SettlementReadyBlock`：4 家准备 chip + 金色「准 备」→「已准备 · 等待其他玩家（n/4）」，机器人自动准备；修复打完第二局不开第三局）。安装包 `dist/datong-huolong-0.8.0-release.apk`（versionCode 19），服务端 `0.8.0`。

> **0.7.0（2026-12-16）**：参考同城游/欢乐斗地主补齐三块——① **记牌器**（更多菜单入口，弹窗：未露面/未见分牌/已露面 + 大王/小王/级牌/2 + 级牌/2/A→3 × ♠♥♦♣ 网格，主花色列高亮、5/10/K 金底，口径 162−手牌−已出牌−已公开底牌，重连由 `game.sync.playedCards` 补齐）；② **真实音效与古风背景音乐**（`SoundManager.kt` + `scripts/gen-audio.py` 合成的 6 条音效 + 24s 循环 BGM）；③ **出牌入场动效与桌面分脉冲**。安装包 `dist/datong-huolong-0.7.0-release.apk`（versionCode 18），服务端 `0.7.0`。

> **0.6.4（2026-12-16）**：采纳同城游规则「栽王（截王）用大王换底牌中同张数的非分牌（5/10/K 不换）；有人栽王时底牌所有人可见」，牌桌顶栏新增「看分 / 上轮 / 看底」，座位旁新增各家累计「抓分」与当前玩家倒计时，规则页同步；安装包 `dist/datong-huolong-0.6.4-release.apk`（versionCode 12）。

Kotlin + Jetpack Compose + OkHttp WebSocket。
阶段 4 打通「连接 → 协议 → 状态仓库 → 大厅 / 房间」；
阶段 5 补齐牌桌：手牌渲染、选牌、亮主 / 埋底 / 扣王 / 出牌交互、本地非法提示、结算面板；
**阶段 6 补上传输加密（wss + 公钥指纹固定）与 release 签名打包；0.6.1 新增「机器人补位」；0.6.2 新增横竖屏切换、晋北牌桌美术重做、连接超时/取消、回合震动提醒与规则速查；0.6.3 新增「提示出牌」「语音播报」「邀请好友」，并修复首局结算后不自动续打的 BUG（服务端宽限重试 + `room.nextRound` 手动立即开下一局），安装包 `dist/datong-huolong-0.6.3-release.apk`。**

## 1. 当前能力

| 能力 | 状态 |
|---|---|
| 连接服务器（地址归一化：`1.2.3.4` / `http://…` / `ws://…` 都认） | ✅ 阶段 4 |
| 握手 `hello` / `hello.ok`，协议版本 1 | ✅ 阶段 4 |
| 断线自动重连（1s→2s→4s→8s→15s 封顶），带 token 走 hello 恢复原座位 | ✅ 阶段 4；**阶段 6 起只对网络类失败重连**，TLS/指纹类失败直接停下报原因 |
| 应用层 ping（20s）+ OkHttp 协议级心跳（20s） | ✅ 阶段 4 |
| 建房 / 进房 / 准备 / 开局 / 踢人 / 解散 / 离开 | ✅ 阶段 4 |
| 房间页四座位卡（房主、准备、离线、托管、手牌数） | ✅ 阶段 4 |
| 牌桌页：四座位方位（对家上 / 上家左 / 下家右 / 我下方）+ 实时手牌数 + 庄 / 托 / 离 角标 | ✅ 阶段 5 |
| 顶栏信息条：庄家归属、主花色、本局级牌、双方级别、闲家分 /120、底牌大王数 | ✅ 阶段 5 |
| 手牌排序与网格渲染：主牌在前（大王→小王→主级牌→副级牌→主2→副2→主花色 A→3）、副牌按 ♠♥♦♣ A→3；主牌淡金底 + 「主」角标 | ✅ 阶段 5 |
| 手牌私有提示「共 N 张牌，主牌 M 张」「已选 K 张」 | ✅ 阶段 5 |
| 点选：亮主/扣王阶段只允许点大王（其余压暗）；埋底阶段可点 6 张；出牌阶段最多 3 张；选中上浮 + 金边 + 金点 | ✅ 阶段 5 |
| 出牌区：四家各自出牌贴在自己方位（小牌 24×34dp），新墩自动清空 | ✅ 阶段 5 |
| 中央状态：阶段名 + 倒计时（亮主 12s / 埋底 30s / 扣王 15s / 每回合 60s）+ 轮到谁 / 「上墩：X 拿下 +N 分」 | ✅ 阶段 5 |
| 亮主面板：1 张大王「亮主」、比当前更多张「反主」；显示当前最高张数 | ✅ 阶段 5 |
| 埋底面板（仅庄家）：45 张里选正好 6 张；选含大王给出黄色提醒（会广播「你扣了 N 个大王」） | ✅ 阶段 5 |
| 扣王面板：有王选王「扣王 N」/「不扣」，没王只给「不扣」；提交后显示已表态等待 | ✅ 阶段 5 |
| 出牌面板：轮到自己才可点「出牌」；本地提示见下；非自己回合显示「等待 X 出牌…（剩 Ns）」 | ✅ 阶段 5 |
| 结算面板：闲家墩分 / 抠底与底分×2 / 闲家最终分 / 底牌牌面 / 胜方 / 升级（摘星 3N 级）/ 双方级别 / 积分变化 / 下局庄家 | ✅ 阶段 5 |
| 本场结束（打过 A）后在等待大厅显示整场结果 | ✅ 阶段 5 |
| 重连同步：`game.sync` 恢复本墩已出的牌、当前出牌人、桌面分、手牌数、窗口 deadline | ✅ 阶段 5 |
| 上行动作防连点：`pending` 在途门闩（收到下一帧 / 报错 / 6 秒兜底清空） | ✅ 阶段 5 |
| 系统公告流水（最近一条播报在牌桌显示；全部流水仍在等待页） | ✅ 阶段 4/5 |
| **wss + 证书指纹固定（阶段 6）**：连接页新增「证书指纹」栏（`sha256/<base64>`，可整串或 44 位 base64，自动归一化并记住）；`PinTrustManager` 握手时比对叶子证书公钥 SPKI 的 SHA-256，不等即抛「证书指纹不匹配，已拒绝连接（服务器换了证书或指纹填错）」；再调 OkHttp `CertificatePinner.check(host, leaf)` 复核一次；主机名校验照常生效 | ✅ 阶段 6，`TlsPinTest` 7 用例 |
| **失败分类**：指纹不匹配 / 证书与地址不匹配 / 自签未填指纹 / 明文被禁 / 地址或指纹格式错 → `fatal`，停止重连、按钮恢复「连接服务器」、红条 + 系统公告写明原因；断网 / 端口没起等网络类失败 → 自动重连退避 | ✅ 阶段 6，模拟器实测 |
| **输入合法性**：指纹格式不对时本地直接提示不发连接；release 包 manifest `usesCleartextTraffic=false`，只允许 `wss://`/`https://`（debug 包仍可 `ws://` 内网调试） | ✅ 阶段 6 |
| **release 签名**：`keystore.properties` + `android/keystore/huolong-release.jks`，`assembleRelease` 产出已签名 0.6.3 包 | ✅ 阶段 6 |
| **机器人补位（0.6.1）**：等待页房主新增「机器人补位（补满 N 个空位）」→ 一键把空位补成 `机器人1/2/3`（状态「已准备 · 机器人」，按钮变「已坐满 4/4 · 可移出机器人换真人」）；机器人座位牌桌徽标显示「机」，等待页「移出机器人」可释放座位换真人；`SeatView.isBot` 解析自 `room.state` | ✅ 0.6.1，云端模拟器单人整局实测 |
| **横竖屏切换（0.6.2）**：连接页 / 大厅 / 等待页 / 牌桌顶栏统一提供「竖屏 / 横屏」按钮（`OrientationToggle` → `requestedOrientation`）；Manifest `screenOrientation=unspecified` + `resizeableActivity=true` + `configChanges` 加 `screenLayout|smallestScreenSize`；横屏宽屏大厅与等待页双栏、牌桌左桌右牌，竖屏上下布局，手牌网格按可用宽度自动算每行张数（竖屏 16 张/行、横屏 12 张/行） | ✅ 0.6.2，BlueStacks 实测横竖切换 |
| **美术重做（0.6.2）**：晋北牌桌「墨绿绒布 + 暖金描线 + 米白」主题（`Theme.kt`）；新 `TableBackdrop` / `OrnamentCard` / 金线画框 / 绒布渐变；扑克牌重画（米白纸面渐变、左上点数花色 + 中央大花色 + 右下倒置花色、主牌金边 + 金色「主」角标、大王深红烫金 / 小王墨青、选中上浮 9dp + 金边 + 底部金条）；结算底牌用 `DisplayCardFace`；新增自适应应用图标（深绿底 + 米白金边卡 + 朱红方片 + 金星） | ✅ 0.6.2 |
| **连接防呆（0.6.2）**：默认预填测试服 `wss://101.33.228.31:8080` 与云证书指纹，新增「填入测试服」按钮；连接中显示进度 + 「取消连接」；11 秒看门狗超时转为失败并提示「连接超时（11 秒）…」，不再无限转圈 | ✅ 0.6.2 |
| **回合提醒与规则页（0.6.2）**：轮到自己震动 220ms + 提示音，剩 10s / 5s 短震；牌桌全程 `keepScreenOn`；新增「规则」弹窗（牌型、大小、跟牌、亮主/反主、抠底/升级、摘星、机器人测试）；跟牌提示片显示「必须跟主牌 N 张」/「必须跟 ♥红桃 N 张」 | ✅ 0.6.2 |
| **提示出牌（0.6.3）**：牌桌 PLAYING 操作栏新增「提示」按钮；`HandRules.suggestPlays` 按首家/跟花色/跟主牌/断门规则生成全部合法候选（单张/对子/三张），省牌优先排序；点「提示」自动选中候选并显示「提示 1/N · 单张/对子/三张 · 可出」，连点循环下一候选；服务端仍权威校验 | ✅ 0.6.3，BlueStacks 两局 76 次提示出牌实测 |
| **语音播报（0.6.3）**：新增 `ui/VoiceCoach.kt`（系统 `TextToSpeech` 中文，Manifest 声明 TTS_SERVICE queries，失败静默降级）；播报轮到你出牌（含跟牌花色提示）、亮主/埋底/扣王/开始出牌、第 N 局结算胜方与升级、下局开始；牌桌顶栏「语音开 / 语音关」开关持久化到 `Prefs.voiceEnabled`（默认开） | ✅ 0.6.3，开关与降级实测；真机发声需系统 TTS 引擎 |
| **邀请好友（0.6.3）**：等待页新增「邀请好友加入房间」→ 弹出邀请文本（房间码 / 房间密码 / 内测服地址，不含任何下载链接，注明仅限私下内测）→「复制邀请」写剪贴板或「系统分享」走 `Intent.ACTION_SEND` 分享面板；`GameStore` 内存保存本次进房密码（不落盘，离开清空） | ✅ 0.6.3，蓝叠弹窗/复制实测 |
| **首局后继续打 BUG 修复（0.6.3）**：服务端 `room.ts` 结算后真人短暂离线（息屏/切后台/心跳抖动）不再立刻 `abortRound('no_human_online')`，改为每 5 秒宽限重试（最多 24 次≈2 分钟），真人 `markConnected` 立即续开；新增 `room.nextRound` 协议，结算页新增「立即开始下一局」按钮，宽限超时回 WAITING 后等待页仍显示「继续下一局」兜底；服务端镜像升 `0.6.3` | ✅ 0.6.3，公网实测第 1 局结算 6 秒后自动开第 2 局、第 2 局结算 2 秒后点按钮立即开第 3 局（升级 4:3） |
| 上架、支付、筹码、公开房间列表 | ❌ 按需求永不实现 |

## 2. 本地提示的口径（只提示，不判定）

客户端唯一的「规则代码」是 `data/HandRules.kt`，**只决定按钮可不可点 + 提示文案**，
不发帧、不改手牌、不参与算分；能不能出、谁大谁小、升几级全看服务端帧，被拒时 `ERR_ILLEGAL_PLAY` 原样弹 NoticeBar。
口径逐条对照 `server/src/game/{trump,follow,pattern,declare}.ts`：

| 场景 | 本地提示 |
|---|---|
| 首家出牌 | 只能单张 / 对子 / 三张（同点同花色），否则「首家出牌只能是单张、对子或三张」 |
| 跟牌张数 | 必须与首家张数一致，否则「需出 N 张，已选 K 张」 |
| 跟副牌花色 | 有该花色（不算主牌里的 2/级牌）必须跟；不够则先把手里该花色全出再补其他牌 |
| 跟主牌 | 主牌 ≥ 首家张数必须全跟主牌；不够则把手上主牌全交出再补其他牌 |
| 断门 | 可毙、可垫副、**也可垫主牌**（v1.2 已确认）；不要求同牌型（对子可以拆成两张散牌跟） |
| 亮主 / 反主 | 只能大王；选定张数必须严格多于当前最高张数（1 张亮主、2 张反主） |
| 埋底 | 正好 6 张；含大王给出不阻断的黄色提醒 |
| 扣王 | 只能扣大王；空选请点「不扣」 |

## 3. 目录

```
android/
├─ settings.gradle.kts               # 阿里云 Maven 镜像前置
├─ build.gradle.kts                  # AGP 8.7.3 / Kotlin 2.0.21 / Compose 编译器插件
├─ gradle.properties
├─ gradlew / gradlew.bat / gradle/wrapper/*   # Gradle 8.9，已带官方 wrapper jar
├─ keystore/huolong-release.jks      # 【阶段6】release 签名 keystore（勿外传，务必备份）
├─ keystore.properties               # 【阶段6】签名四字段（storeFile/storePassword/keyAlias/keyPassword，不进版本库）
└─ app/
   ├─ build.gradle.kts               # compileSdk 35 / minSdk 24 / target 35 / JVM 17 / versionCode 11 / versionName 0.6.3
   └─ src/
      ├─ main/
      │  ├─ AndroidManifest.xml      # INTERNET + ACCESS_NETWORK_STATE + VIBRATE；TTS_SERVICE queries（0.6.3）；自适应图标；screenOrientation=unspecified；usesCleartextTraffic=${usesCleartextTraffic}（release=false，debug=true）
      │  ├─ res/values/{strings,themes,colors}.xml
      │  ├─ res/drawable/ic_launcher_foreground.xml
      │  ├─ res/mipmap-anydpi-v26/ic_launcher(.round).xml
      │  ├─ res/mipmap-anydpi/ic_launcher(.round).xml
      │  └─ java/com/datong/huolong/
      │     ├─ HuolongApp.kt         # Application + AppGraph 单例
      │     ├─ MainActivity.kt       # 只有一个 Activity，Compose 全包
      │     ├─ net/Protocol.kt       # 信封编解码 + 全部帧类型常量 + JSON 安全读字段（CLIENT_VERSION=android-0.6.3，含 ROOM_NEXT_ROUND）
      │     ├─ net/WsClient.kt       # 一条 WS 的生命周期 + 【阶段6】PinTrustManager / friendlyFailure(reason, fatal)
      │     ├─ net/CertPin.kt        # 【阶段6】证书指纹归一化（sha256/… 或 44 位 base64）与格式校验
      │     ├─ data/Model.kt         # Card / SeatView / GameView / RoomState / TrickResult / Settlement
      │     ├─ data/Parse.kt         # JSON→模型，所有字段带兜底
      │     ├─ data/Prefs.kt         # 地址、指纹、昵称、token、【0.6.3】voiceEnabled；默认预填测试服 wss://101.33.228.31:8080 + 云指纹
      │     ├─ data/GameStore.kt     # 【核心】状态仓库 + 帧分发 + 重连 + 上行命令 + pending 门闩 + 【0.6.3】roomPassword/nextRound/setVoice
      │     ├─ data/HandRules.kt     # 【阶段 5/0.6.3】排序 + 牌型识别 + 亮主/埋底/扣王/出牌提示 + suggestPlays 合法候选生成
      │     └─ ui/
      │        ├─ Theme.kt           # 【0.22.0】动态主题引擎：三套 HuolongScheme（墨玉鎏金/大同灯会/云冈石青）+ 三套 TableBackdrop/OrnamentCard/GoldDivider
      │        ├─ ThemePickerDialog.kt # 【0.22.0】大厅主题选择器（迷你预览 + 色板 + 即时切换）
      │        ├─ Common.kt          # collectState / NoticeBar / GoldButton / GhostButton / OrientationToggle / SectionTitle
      │        ├─ CardViews.kt       # 【0.6.2】HandCardFace（44×64）/ MiniCardFace（28×40）/ DisplayCardFace（34×48）
      │        ├─ VoiceCoach.kt      # 【0.6.3】系统 TextToSpeech 中文语音播报封装（轮到你/阶段/结算），失败静默降级
      │        ├─ GameTableScreen.kt # 【0.6.3】牌桌页：横竖响应式、提示按钮循环候选、语音开关/播报、结算页「立即开始下一局」
      │        ├─ RulesDialog.kt     # 【0.6.2】规则速查弹窗
      │        ├─ HuolongRoot.kt     # 未连接→连接页；已连接未进房→大厅；进房→ RoomScreen
      │        ├─ ConnectScreen.kt   # 【0.6.2】品牌圆徽、连接中进度+取消、填入测试服按钮、右上角横竖切换
      │        ├─ LobbyScreen.kt     # 【0.22.0】品牌印章区 + 入口条 + 创建/加入入口卡 + 主题/战绩弹窗
      │        └─ RoomScreen.kt      # 【0.6.3】等待页邀请好友弹窗（复制邀请/系统分享）+ 宽限兜底「继续下一局」
      └─ test/java/com/datong/huolong/
         ├─ data/HandRulesTest.kt  # 【阶段 5/0.6.3】16 个纯 JVM 单测（排序/牌型/亮主/埋底/扣王/出牌提示 + suggestPlays 5 个）
         ├─ net/CertPinTest.kt     # 【阶段6】3 个单测：指纹归一化（sha256/… ↔ 44 位 base64）、非法格式拒绝
         └─ net/TlsPinTest.kt      # 【阶段6】7 个真实握手测试（MockWebServer + 自签证书 A/B）
```

## 4. 阶段 5 关键设计

1. **状态仓库只信帧**：手牌仍是 `game.dealt` 覆盖 + 自己 `game.played` 扣 id；新增 `handCounts`（四家实时手牌数，
   由 `room.state` / `game.dealt` / `game.played` / `game.turn` / `game.sync` 的 `handCount` 维护，因为对局中服务端不再广播 `room.state`）。
2. **窗口倒计时**：亮主 / 扣王用帧里自带的 `deadline`；`game.turn.deadline` 是每回合倒计时；埋底服务端没有专门 deadline 帧，
   进 `BURY` 时用本地时间 +30s 估一个展示值（`GameStore.BURY_WINDOW_MS`，与服务端 `beginBury` 的 30_000 对齐），`game.bottomTaken` 再校准。
3. **亮主/反主判断**：`declaredCount` 跟 `game.declared` 的 `bigJokerCount`（服务端按「最后一次亮牌」做严格更多校验，与本地提示一致）；
   `game.redeal` / `game.declareWindow` 清零。
4. **扣王的「已表态」**：`game.zhaixingSubmitted` 只在有人**扣王**时广播，「不扣」不会组播；
   所以客户端在 `skipZhaixing()` / `zhaixing()` 时先乐观置位，扣王窗口内收到 `error` 就复位，相位切走由 `room.state` 复位。
5. **上行动作防连点**：`markPending(type)` 记录在途动作，收到任意业务帧（含 `error`）清空，另有 6 秒兜底；
   按钮 `enabled = 本地提示通过 && pending == null`。`declare/bury/zhaixing/skip/play` 只发意图、参数就是选中牌的 id 列表。
6. **重连恢复**：`game.sync` 带 `plays` / `currentSeat` / `deadline` / `leadSuit` / `leadCount` / `handCounts` / `bigJokerInBottom`，
   覆盖式重建 `trick`、`turn`（含首家花色，供本地提示用）；窗口阶段（DECLARE/BURY/KOUWANG）同步时同时取 `deadline` 恢复倒计时。
7. **手牌网格**：按 `BoxWithConstraints` 的可用宽度算每行几张（360dp 屏 8 张/行，39 张约 5 行，45 张 6 行），
   可滚动；选中卡上浮 7dp，行距 7dp 留出上浮空间，首行留 8dp 让上浮的牌不被裁剪。
8. **选牌清理**：手牌集合变化（出牌/埋底/摘星退还）→ 把不在手里的选中项剔掉；阶段切换 / 换局 / 换 `trickIndex` → 清空选择。
9. **结算**：`game.settled` 解析成 `Settlement`（含底牌牌面、抠底、升级原因、积分变化、下一局庄家），`SETTLING` 阶段下半屏换成结算面板；
   下一局 `DEALING` 广播到来时清空。`matchOver` 时会话切 `FINISHED`，路由回等待大厅并显示整场结果。

## 4.1 阶段 6 关键设计：wss 证书指纹固定、失败分类、release 签名

1. **为什么不用 OkHttp 的 `builder.certificatePinner(...)` 直接挂**（阶段 6 血泪）：
   OkHttp 内置 pin 校验前要过 `CertificateChainCleaner`，而 cleaner 在 `OkHttpClient.Builder.build()` 时用
   `trustManager.acceptedIssuers` 建信任根索引；我们自定义的 `PinTrustManager` 不是 CA 列表（信任的是「这一把公钥」），
   `acceptedIssuers` 为空 → 内置校验把对端证书清成空链 → **正确指纹也会被拒**（`TlsPinTest.correctPin_opens` 曾因此失败）。
2. **最终方案**（`WsClient.kt`）：
   - 不再给 `OkHttpClient.Builder` 挂 `certificatePinner(...)`，只保留 `builder.sslSocketFactory(sslContext.socketFactory, trust)`；
   - `PinTrustManager(host, pin)` 在 `checkServerTrusted` 里自己算叶子证书 `sha256(leaf.publicKey.encoded)`，与预期指纹逐字节比较，不等即抛 `CertificateException("证书指纹不匹配，已拒绝连接（服务器换了证书或指纹填错）")`；
   - 再显式调用 OkHttp 的 `pinner.check(host, leaf)`（public API，绕过 cleaner）做第二道同口径校验；
   - 主机名校验照常由 OkHttp 走系统默认（证书 SAN 必须含连接用的 IP/域名）。
3. **指纹输入**（`net/CertPin.kt` + `ConnectScreen`）：连接页新增「证书指纹（wss 自签证书必填）」输入框；
   `CertPin.canonicalize` 接受整串 `sha256/<base64>` 或裸 44 位 base64，去掉空白后归一化成 `sha256/…`；留空 = 不固定指纹（走系统 CA 校验）；
   格式不对本地直接 `notice("提示", …)` 不发连接；指纹随 `Prefs.certPin` 记住。
4. **失败分类 `fatal`**（`WsClient.Listener.onClosed(reason, fatal)` + `GameStore.onClosed`）：
   - `fatal=true`：证书指纹不匹配 / 证书与服务器地址不匹配（hostname not verified）/ 服务器证书不被信任（自签未填指纹）/ 明文被禁 / 地址不合法 / TLS 配置失败；
     → `GameStore` 记日志「连接被拒绝：…」、**停止重连**、`link=FAILED`、系统公告 + `NoticeBar("连不上服务器", reason)`，连接页按钮恢复「连接服务器」、三栏可改；
   - `fatal=false`：断网、端口没起、超时、对端正常关闭 → 记日志「连接断开：…」→ 退避重连 1s→2s→4s→8s→15s 封顶（不变）。
5. **release 签名与明文开关**：`app/build.gradle.kts` 读 `android/keystore.properties`（存在则给 release 挂 `signingConfigs.release`）；
   manifest 的 `usesCleartextTraffic` 用占位符 `${usesCleartextTraffic}`， release 构建注入 `false`（只允许 wss/https），debug 为 `true`（内网 `ws://` 调试）。
   0.6.0 实测：`apksigner verify` DN `CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`；
   `aapt dump badging`：`versionCode=8 versionName=0.6.0`，权限仅 `INTERNET`、`ACCESS_NETWORK_STATE`；APK 6,993,142 字节。

## 5. 构建

### 用 Android Studio（推荐）

1. 装 Android Studio（自带 JDK 17 与 SDK Manager）。
2. `File → Open` 选 `android` 目录（**不是**仓库根目录）。
3. 首次同步会按 `gradle/wrapper/gradle-wrapper.properties` 拉 Gradle 8.9。
4. 直接 Run，或 `Build → Build Bundle(s)/APK(s) → Build APK(s)`。

### 用命令行

需要 JDK 17 + Android SDK（`ANDROID_HOME` 指向 SDK 根，或写 `android/local.properties` 里 `sdk.dir=…`）。

```powershell
cd android
.\gradlew.bat assembleDebug        # 产物：app\build\outputs\apk\debug\app-debug.apk（允许 ws:// 明文，内网调试用）
.\gradlew.bat assembleRelease      # 【阶段6】产物：app\build\outputs\apk\release\app-release.apk（需 keystore.properties）
.\gradlew.bat testDebugUnitTest    # HandRulesTest 11 + CertPinTest 3 + TlsPinTest 7 = 21 个单测（纯 JVM，不需要模拟器）
```

release 打包、keystore 生成与校验的完整步骤见 `../docs/deploy.md` §6。

国内网络如果卡在下载 Gradle，把 `gradle/wrapper/gradle-wrapper.properties` 的
`distributionUrl` 换成镜像，例如：
`https\://mirrors.cloud.tencent.com/gradle/gradle-8.9-bin.zip`

### 本机实测（2026-12-15）

这台机器上装了一套**便携工具链**，不写系统环境变量、不动注册表：

| 组件 | 路径 |
|---|---|
| JDK 17 | `C:\Users\tong\.android-toolchain\jdk\jdk-17.0.21.1+2` |
| Android SDK（platform 35 + build-tools 35.0.0 + platform-tools 37） | `C:\Users\tong\.android-toolchain\sdk` |
| Gradle 8.9 | `C:\Users\tong\.android-toolchain\gradle\gradle-8.9` |
| 工程内 SDK 指向 | `android/local.properties` 的 `sdk.dir`（已 gitignore） |

```powershell
$root = "C:\Users\tong\.android-toolchain"
$env:JAVA_HOME = "$root\jdk\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "$root\sdk"
& "$root\gradle\gradle-8.9\bin\gradle.bat" -p . --console=plain --no-daemon assembleDebug
& "$root\gradle\gradle-8.9\bin\gradle.bat" -p . --console=plain --no-daemon testDebugUnitTest
```

实测结果（阶段 5，2026-12-16）：`assembleDebug` → `BUILD SUCCESSFUL`，产物 9,437,724 字节（9.0 MB）
（`dist/datong-huolong-0.5.2-debug.apk`，SHA256 `412828E3…E499D1`），
`aapt dump badging` 显示 `package=com.datong.huolong` `versionCode=7` `versionName=0.5.2` `minSdk=24` `targetSdk=35` `label=大同攉龙`；
`testDebugUnitTest` → `HandRulesTest` 11 个用例全过（0 failures）。

实测结果（0.6.1，2026-12-16）：`testDebugUnitTest assembleRelease` → `BUILD SUCCESSFUL`
（21 个单测全过），`app-release.apk` → `dist/datong-huolong-0.6.1-release.apk`，6,993,142 字节，
SHA256 `B7BB93E1C26592E21934C9C1776C20ED0B0F535CD05D4D6CAA4DAF21EB37DA94`；
`versionCode=9 versionName=0.6.1`，签名与 0.6.0 相同（证书 SHA-256 `0affe200…38444`）。

实测结果（0.6.2，2026-12-16）：`testDebugUnitTest assembleRelease` → `BUILD SUCCESSFUL`
（21 个单测全过），`app-release.apk` → `dist/datong-huolong-0.6.2-release.apk`，**7,045,642 字节**，
SHA256 `9E972DD2B1DF07D994CF33FC41613F5B86C0799082359121235E19E2E79CD955`；
`aapt dump badging`：`package=com.datong.huolong` `versionCode=10 versionName=0.6.2` `minSdk=24` `targetSdk=35` `label=大同攉龙`，
权限 `INTERNET`、`ACCESS_NETWORK_STATE`、`VIBRATE`（+AndroidX 自动声明 `com.datong.huolong.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`），release manifest `usesCleartextTraffic=false`；
`apksigner verify --print-certs`：DN `CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`，证书 SHA-256 `0affe200c84353d764c2de6aad93c69613f6ad08d4a08cad9b924fafbe638444`（与 0.6.0/0.6.1 同一签名）。

实测结果（0.6.3，2026-12-16）：服务端 `npm test -- --reporter=dot` → **88 个单测全过**（`room.test.ts` 新增宽限重连续开、`room.nextRound` 手动/WAITING 兜底 2 个）；Android `gradle testDebugUnitTest assembleRelease` → `BUILD SUCCESSFUL`（**26 个单测全过**：`HandRulesTest` 16 + `CertPinTest` 3 + `TlsPinTest` 7），`app-release.apk` → `dist/datong-huolong-0.6.3-release.apk`，**7,062,086 字节**，SHA256 `564E31556011D54D8F10E21DDF8204EE20ED69649957239D592F0F6F146DA9E8`；`aapt2 dump badging`：`package=com.datong.huolong` `versionCode=11 versionName=0.6.3` `minSdk=24` `targetSdk=35`；`apksigner verify --print-certs` 通过（证书 SHA-256 同上，与旧版同签名）。

### 0.6.3 提示出牌 / 语音播报 / 邀请好友 / 首局后继续 BUG 修复实测（2026-12-16 15:35–16:10，BlueStacks 5 China + 腾讯云 101.33.228.31:8080）

- **云端**：只上传 `server/src/rooms/room.ts`、`server/src/ws/handlers.ts` 与改 tag 的 `docker-compose.yml` 到 `~/huolong/server`，`docker compose up -d --build`；镜像升为 `datong-huolong-server:0.6.3`，容器 `huolong-server` `Up (healthy)`；日志 `rooms.restored count:3`、`server.listening port:8080 tls:true`，证书指纹不变。
- **连接 / 建房**：安装 0.6.3 APK（`versionCode 11`），公网 wss + 云指纹连接成功；建房 **KBT4JQ**（密码 `test6327`，P1 坐 S0）→ 等待页出现「邀请好友加入房间」→ 弹窗显示「房间码：KBT4JQ / 房间密码：test6327 / 服务器：wss://101.33.228.31:8080 / 需已安装内测包；仅限私下内测，勿公开转发」（无下载链接）→ 点「复制邀请」弹窗关闭（`01-invite-dialog-landscape.png`）。
- **语音开关**：牌桌顶栏「语音开」→ 点击变「语音关」→ 再点回「语音开」，不崩溃（`02-table-voice-on-declare.png` / `03-table-voice-off.png`）。BlueStacks Pie64 无系统 TTS 引擎（`pm list packages | grep -i tts` 无输出、`tts_default_synth=null`），模拟器只验证开关与静默降级，**实际发声需在装有中文 TTS 的真机确认**。
- **提示出牌 + 首局后自动续局**：机器人补位 → 准备 → 第 1 局机器人亮主 ♦（级牌 3）。`server/scripts/ui-solo-driver.mjs` 开 `USE_HINT=1`，每回合点「提示」再点「出牌」，日志记录「提示 i/N · 单张 · 可出 → 出牌」**共 76 次**全部被服务端接受；期间蓝叠心跳超时一次（`conn.heartbeat.timeout` 07:51:14Z），App 自动重连 `conn.resumed` 07:51:29Z 并继续原局。第 1 局 07:56:35 结算：闲家 115 分、抠底成功但底分 0、闲家 <120 → 对方胜不升级，级别 3:3、积分 0/0；**07:56:42（6 秒后）自动开第 2 局**（主 ♦、级牌 3、庄家机器人3），`solo-settled-r1.png`。
- **升级 + 手动立即开下一局**：第 2 局 08:01:57 结算：我方胜、常规升 1 级、级别 **4:3**、积分 **+10/−10**、下局庄家 P1（`solo-settled-r2.png`）；驱动点结算页「立即开始下一局」（`room.nextRound`），**2 秒后（08:02:01）直接进入第 3 局**庄家埋底（级牌 4、主 ♦、级别 4:3），`solo-manual-next-r3.png`。
- **提示选中态**：第 3 局抓到 `solo-hint-selected-r3.png`：选中的 ♥7 上浮金边、右上「已选1张」、底部「提示 1/50 · 单张 · 可出」、出牌按钮金色可用。
- **宽限重试线上验证**：第 3 局 08:08:42 结算后驱动已点「离开」，服务端连续记录 `room.nextRound.deferred{retry:1..}`（每 5 秒一次，最多 24 次≈2 分钟）而非立刻 `abortRound`，证明息屏/离开不再导致结算后牌桌瞬间重置。
- **差异说明**：整局 E2E 使用首个 0.6.3 构建（SHA256 `6DF71705…4246`）；最终包仅多一处「提示文案优先级」显示修复，已重装到 BlueStacks 并启动到连接页，未重跑整局。
- **未完成项**：三星 S20 本轮 USB ADB 离线，0.6.3 未在 S20 实机安装；语音播报真机发声待真机复测。证据：`docs/screens/v063/report.json`、同目录 `01`～`03` 截图及 `run/solo-driver.log`。

### 0.6.2 横竖屏 + 美术升级实测（2026-12-16 14:52–15:06，BlueStacks 5 China + 腾讯云 101.33.228.31:8080）

- 服务端仍为 0.6.1（0.6.2 只改客户端），无需重部署；安装 `dist/datong-huolong-0.6.2-release.apk`（versionCode 10）。
- **连接页**：默认预填 `wss://101.33.228.31:8080` + 云指纹 + 昵称 P1；横屏（1920×1080）→ 点右上角「竖屏」→ 竖屏（1080×1920）→ 点「横屏」切回，按钮文案随当前方向变化（`01-connect.png` / `02-connect-portrait.png`）。
- **大厅 / 等待页**：竖屏上下堆叠、横屏左右双栏（创建/加入并排，座位 2×2 + 操作/公告并排）；密码 `test1234` 建房 **RKPHGH** → 点「机器人补位」补成 `机器人1/2/3`「已准备 · 机器人」→ 房主准备 → 开始对局（`03/05/07/08/09*.png`）。
- **第 1 局**：亮主窗口 P1 点 1 张大王 →「亮主」→ 定主 **♠ 黑桃**、级牌 3；庄家收底 45 张（新牌面 16 张/行，主牌金边 +「主」角标、大王深红、小王墨青）；竖屏/横屏切换不丢状态（`10/13b/14*.png`）。
- **出牌与结算**：`server/scripts/ui-solo-driver.mjs` 适配 0.6.2 金色提示片（「必须跟主牌 N 张」/「必须跟 ♥红桃 N 张」）后纯 UI 打满 39 墩；结算「第 1 局结算 · 我方 胜」：闲家 70 分未抠底 → 我方升 1 级（4:3），积分 +10/−10，下局庄家 机器人2(S2)；6 秒后自动进第 2 局（主 ♠、级牌 4）。`23-settled-portrait.png`。
- **第 2 局横屏牌桌**：左牌桌 + 右 39 张手牌（12 张/行），顶部「必须跟 ♥红桃 1 张」，中央「第 1 墩 轮到你出牌 剩 23s」；点「规则」弹出规则速查弹窗 →「知道了」；点「离开」→ 确认 → 回大厅仍保持连接（`19/20/22*.png`）。
- **未完成项**：三星 S20 当前仅蓝牙连接、USB ADB 离线，0.6.2 未在 S20 实机安装（需重新插线开 USB 调试后 `adb install -r dist\datong-huolong-0.6.2-release.apk`）。
- 证据：`docs/screens/v062/report.json` 与同目录截图、`docs/screens/v062/run/solo-driver.log`。

### 0.6.1 内置机器人单人实测（2026-12-16，BlueStacks 5 China + 腾讯云 101.33.228.31:8080）

- 安装 `dist/datong-huolong-0.6.1-release.apk`，连接 `wss://101.33.228.31:8080` + 指纹 `sha256/xKVCeTaX7dUuETHsKXQvav18TLSKoGmgyLHaAWYtcpU=` / 昵称 P1。
- 大厅填密码 `test1234` → 建房 **NECMV5**（S0 房主）→ 点「机器人补位（补满 3 个空位）」→ S1/S2/S3 为 `机器人1/2/3`「已准备 · 机器人」→ 点「准备」→「开始对局」。
- 第 1 局：P1 无大王，4 秒后 `机器人2` 自动亮主 1 张大王（主 ♥ 红桃、级牌 3）；机器人自动埋底、自动跳过扣王；`server/scripts/ui-solo-driver.mjs` 驱动 App 出牌 38 次 + 首墩超时服务端托管 1 次，39 墩无非法报错。
- 结算：闲家 105 分、未抠底（庄家保底成功）→ 我方胜升 1 级（常规），级别 我方 4 : 对方 3，积分 +10 / −10，下局庄家 P1；6.004 秒后服务端自动开第 2 局（主 ♥、级牌 4、三家机器人 39 张带「机」徽标）。
- 「离开」确认后回大厅仍保持连接。证据：`docs/screens/bots-e2e/report.json` 与同目录截图、`run/solo-driver.log`。

实测结果（阶段 6，2026-12-16）：`testDebugUnitTest assembleRelease` → `BUILD SUCCESSFUL`
（`HandRulesTest` 11 + `CertPinTest` 3 + `TlsPinTest` 7 = **21 个单测全过，0 failures**），
`app-release.apk` → 复制为 `dist/datong-huolong-0.6.0-release.apk`，6,993,142 字节，
SHA256 `ED01C194E413E2C17ABC62F1F813755159242AF31E5F80CCCA81BC50C1F50148`；
`apksigner verify --print-certs`：DN `CN=Datong Huolong, OU=Personal, O=Huolong, L=Datong, ST=Shanxi, C=CN`；
`aapt dump badging`：`package=com.datong.huolong` `versionCode=8` `versionName=0.6.0` `minSdk=24` `targetSdk=35`，
权限 `INTERNET`、`ACCESS_NETWORK_STATE`，release manifest `usesCleartextTraffic=false`。

### BlueStacks 5 China 模拟器实测（2026-12-16）

模拟器 `C:\Program Files\BlueStacks_nxt_cn\HD-Player.exe --instance Pie64`（Android 9，1920×1080 → 竖屏 App 渲染 1080×1920，1dp=1.5px），
adb 串口 `127.0.0.1:5555`，模拟器内用 `10.0.2.2:8080` 访问宿主机服务端。
用 `server/scripts/ui-bots.mjs`（3 个协议机器人）+ `server/scripts/ui-driver.mjs`（adb + uiautomator 读取界面、点选按钮的自动玩家）
凑 1 桌真实对局，把 0.5.2 装在模拟器里从头打到结算：

| 环节 | 实测结果 |
|---|---|
| 连接 / 进房 / 准备 / 开局 | 连接页填 `ws://10.0.2.2:8080` + 昵称 → 大厅输房间码 + 密码 → 等待页点「准备」→ 4 人全准备房主开局 ✅ |
| 亮主 → 定主 | 第 1 次发牌 App 没摸到大王，12 秒无人亮主 → 收到「无人亮主，重新发牌」重发；第 2 次 App 有 1 张大王，点选 → 「亮主」→ 定主：主 ♣ 梅花、庄家 S3（App 自己）✅ |
| 庄家收底 + 埋底（45 张） | 手牌 45 张网格（每行 16 张，3 行）；选 1 张大王 + 5 张副牌（大王 ♥4 ♠6 ♥6 ♥6 ♥6）→ 按钮「埋底 6/6」可点 → 埋底成功，手牌回到 39 张 ✅ |
| 扣王 | 底牌已有 1 个大王 → 面板显示「扣王阶段：底牌已有 1 个大王」；App 手里没大王 → 点「不扣」✅ |
| 出牌 39 墩 | 每墩都是 App 按提示选牌点「出牌」（首家单张 / 跟牌单张），39 墩全部被服务端接受，无一次 `ERR_ILLEGAL_PLAY`；中央「第 N 墩 / 轮到谁 / 剩 Ns / 上墩：X 拿下」与顶栏「闲家 x/120、底王 1」同步刷新 ✅ |
| 结算面板（第 1 局，摘星） | 闲家墩分 75、未抠底（庄家方赢下最后一墩，保底成功）、闲家最终 75 < 120 → 我方（庄家方）胜；底牌 1 个大王 → 升 3 级（摘星 3 级覆盖常规升级）；我方 6 · 对方 3；积分 +30 / -30；下局庄家 机器人2（S1，庄家 S3 的对家）—— 与 `server.log` 的 `room.round.settled{winnerTeam:1,upgradeLevels:3,laodi:"zhaixing"}` 完全一致 ✅ |
| 下一局自动开 | 结算 6 秒后自动进第 2 局：主花色沿用 ♣ 梅花、本局级牌 6、顶栏「庄家：对方」「级别 我6·对3」，庄家 S1 带「庄」角标 ✅ |
| 结算面板（第 2 局，常规升级） | 闲家墩分 35、未抠底（保底成功）→ 我方胜，底牌 0 个大王 → 常规升 1 级：我方 7 · 对方 3；积分 我方 40 · 对方 -40（本局 +10 / -10）；下局庄家 P4（S3，我方） ✅ |
| 对局中「离开」 | ①第 2 局 PLAYING 轮到自己时点「离开」→ 确认框 → 「离开」→ 正确回到大厅，服务端以托管打完该局；②第 3 局 KOUWANG（主 ♣ 梅花、级牌 7、级别 我7·对3）再点「离开」→ 同样回到大厅 ✅ |

本轮实测修掉的问题：
1. **对家出牌压住中央「第 N 墩」文字**（0.5.0）：`TableBox` 198dp → 236dp，`CenterStatus` 改 `Alignment.TopCenter + padding(top = 94.dp)`。
2. **对局中离开后卡在 0 张牌的牌桌**（0.5.1 暴露）：服务端 `onRoomLeave` 改为先 `detach` 再 `leaveDuringRound`（原来先广播托管 `room.state` 再解绑，离开者自己又收到一帧把刚清掉的 room 设回来）；
   客户端 `onRoomState` 同时加守卫：`token == null` 时丢弃 `room.state`（正常进房/重连都是先 `session.issued` 再 `room.state`）。
3. **第 2 局起 `game.dealt` 的 `trumpSuit` 是 null**（模拟器打第 2 局时暴露：协议机器人把梅花当副牌、跟主牌时出错）：
   `RoundSession.start()` 里原来先 `dealOnce()` 再恢复 `trumpSuitValue = match.trumpSuit`，而后续局又没有 `game.trumpDecided` 帧；
   改为先恢复主花色再发牌，并补 `session.test.ts` 用例（69 个单测）。App 自己读的是 `room.state`，不受影响。

另外 `settings.gradle.kts` 里加了阿里云 Maven 镜像并放在官方仓库前面——本机访问
`dl.google.com` 拉大文件会被重置，走镜像才拉得下来 AGP 与 Compose 依赖。

### 阶段 6：release 0.6.0 APK 走 wss 实测（2026-12-16，BlueStacks 5 China）

服务端：本机 `node dist/index.js` wss（实测当时 `PORT=8443`；现 `.env.example` 默认已改单端口 `8080`，功能等价。证书 `server/certs/server.crt`，pin `sha256/X9Rpm3AMsF0BfGkSKrlp99FR4chXeaGGBl1LUojwMYs=`，SAN 含 `IP:127.0.0.1,IP:10.0.2.2,DNS:localhost`）；
App 装的是 release 0.6.0（先 `adb uninstall com.datong.huolong` 再装新包，连接页预填被清空后重新输入 `wss://10.0.2.2:8443`）。
详细记录见 `../docs/05-迁移演练记录.md` 二、，证据在 `docs/screens/stage6/` 与 `docs/screens/stage6/e2e-wss/`。

| 环节 | 实测结果 |
|---|---|
| 错误指纹（全 A） | 3 秒内界面弹出红条 **「连不上服务器：证书指纹不匹配，已拒绝连接（服务器换了证书或指纹填错）」** + 链接提示同一句；按钮恢复「连接服务器」、三栏可编辑、**不再重连**；`server.log` 无此次 `conn.open`（TLS 握手即拒）✅ |
| 正确指纹 | 进大厅「已连接 wss://10.0.2.2:8443」，`server.log` 出现 `conn.open c_425b522956fa` ✅ |
| 进房 / 准备 / 开局 | 3 个 wss 机器人建房 `ZACCF2`，App 填房间码+密码入座 S3 → 点「准备」→ 房主 `room.start` ✅ |
| 亮主 / 定主 | 首副牌 12 秒无人亮主 → 服务端重发（attempt=1）；第二副牌 App 点 1 张大王「亮主」→ 定主 **H 红桃、庄家 S3** ✅ |
| 埋底 / 扣王 | 庄家 45 张埋 6 张（大王 ♠4 ♦4 ♣4 ♠6 ♣6）→ 埋王 1 张；扣王窗口无大王点「不扣」→ PLAYING ✅ |
| 39 墩 → 结算 | 闲家 115 分（<120）、保底成功、底牌 1 大王 → **摘星升 3 级（覆盖常规）** 我方 6·对方 3、积分 +30/−30、下局庄家 S1；与 `server.log` `room.round.settled{winnerTeam:1,upgradeLevels:3,laodi:"zhaixing"}` 一致 ✅ |
| 第 2 局自动开 | 6 秒后自动进第 2 局：免亮主、主花色沿用 H、本局级牌 6、庄家 S1 ✅ |
| 离开 / 断开 | 对局中点「离开」→ 确认框 → 回大厅；点「断开」→ 连接页显示「已断开」，地址/指纹/昵称保留 ✅ |

本轮修掉的问题：**指纹不匹配时 App 曾只在「第 N 次重连，N 秒后重试」里空转，不显示原因**——修法是新增 `fatal` 分类（见 §4.1 第 4 条），
`TlsPinTest` 补了 1 个用例（`userClosedNoSocket_refused_isRetryableNotFatal`：端口没人监听仍应可重连）并给三条 TLS 拒绝用例加了 `closedFatal=true` 断言，用例 6 → 7。

## 6. 怎么连服务端

1. 服务器起好 wss（`node dist/index.js` 或 `docker compose up -d`，`.env` 里 `PORT=8080` + `TLS_CERT_FILE/TLS_KEY_FILE`；见 `../docs/deploy.md`）。
2. App 连接页三栏：
   - 服务器地址：`wss://<服务器IP>:8080`
   - 证书指纹：服务器 `server/certs/pin.txt` 里的 `sha256/…`（可直接粘贴整串）
   - 昵称：随便
3. 点「连接服务器」→ 大厅 → 一人「建房并成为房主」拿 6 位房间码，其余三人「加入房间」→ 四人全「准备」→ 房主「开始对局」。

- **release 包只允许 `wss://` / `https://`**（`usesCleartextTraffic=false`）：填 `ws://` 会提示「当前安装包不允许明文连接，请改用 wss:// 并填写证书指纹」，不会重连。
- **debug 包**（`assembleDebug`）仍开明文，可用 `ws://<IP>:8080` 做内网调试，不需要指纹栏。
- 没填指纹连系统信任的正规证书也可以（走默认 CA + 主机名校验）；只填了 base64 裸串会自动补成 `sha256/…`。
- 指纹填错 / 证书换了 / 地址与 SAN 不符：立刻停止并红条说明原因，改对后重新点连接即可。

## 7. 协议对齐

帧格式、类型名与 `docs/01-通信协议-v1.md`（v1.1）逐条对应，`net/Protocol.kt` 里的 `T` 对象就是那张表。
阶段 5 接上的上行帧（`GameStore` 里各一个方法）：

| 上行帧 | 方法 | data |
|---|---|---|
| `game.declare` | `declare(cardIds)` | `{cardIds: [id]}`（1 张亮 / 2 张反，最多 3） |
| `game.bury` | `bury(cards)` | `{cards: [id×6]}` |
| `game.zhaixing` | `zhaixing(cardIds)` | `{cardIds: [id]}`（只允许大王） |
| `game.zhaixing.skip` | `skipZhaixing()` | `{}` |
| `game.play` | `play(cards)` | `{cards: [id]}`（1~3 张） |
| `room.nextRound`（0.6.3） | `nextRound()` | `{}`（结算页「立即开始下一局」/ 等待页「继续下一局」兜底；服务端也兼容 `room.nextRound` 帧） |

服务端按座位裁剪：别人的手牌永远不会出现在任何帧里，`game.dealt` 只发给本人。
所以客户端**不需要也不应该**自己推断别人的牌。

## 8. 手工验收清单（阶段 5 新增项加粗）

| 项 | 怎么验 |
|---|---|
| 连接 / 建房 / 进房 / 准备 / 开局 | 同阶段 4：填错 IP 自动重连；四人到齐都准备后房主开局 |
| 发牌 | 进入「亮主中」，手牌按主牌→副牌排序（未定主时按级牌/2/王排前），底部「共 39 张牌，主牌 M 张」 |
| **亮主** | 手里有大王的玩家：点 1 张大王 → 底部按钮「亮主」可点；点 2 张 → 显示「反主」；别人亮了之后自己选张数不够 → 按钮禁用并提示「反主需要比当前更多的大王」 |
| **反主** | A 亮 1 张后，B 选 2 张大王点「反主」→ 公告「B 用 2 张大王反主」，定主按钮文案变化 |
| **无人亮主** | 12 秒没人亮 → 公告「重新发牌」，手牌刷新、选择清空、倒计时重来 |
| **埋底** | 庄家手牌 45 张、其余 39 张；庄家选满 6 张才能点「埋底 6/6」；选了含大王的牌会出现黄色提醒；埋完公告「庄家埋底完成…」 |
| **扣王** | 扣王面板 15 秒倒计时；有王选王 → 「扣王 N」；点「不扣」→ 立即变「已表态，等待其他玩家…」；没王的玩家只有一个「不扣」按钮 |
| **出牌（首家）** | 轮到庄家时中央显示「轮到你出牌」+ 倒计时；选两张不同花色 → 提示「首家出牌只能是单张、对子或三张」并禁用出牌；选对子 → 提示「已选 2 张 · 对子 · 首家出牌」，出牌按钮可点 |
| **出牌（跟牌）** | 首家出红桃 2 张：选两张红桃 → 可出；选方块 → 提示「首家出的是红桃，有红桃必须跟红桃」；只有 1 张红桃时提示「红桃不够 2 张：需先出掉手里 1 张红桃，再补其他牌」；断门时任意 2 张（含主牌）都可点出牌 |
| **出牌区** | 四家出的牌分别出现在自己的方位（对家上、上家左、下家右、我下方），新一墩开始清空；中央「第 N 墩」递增 |
| **一墩结果** | 一墩结束中央出现「上墩：XX 拿下 +N 分」，顶栏「闲家 x/120」与四家手牌数同步变化 |
| **非法出牌** | 故意断网/用旧帧出牌被服务端拒 → 顶部红条显示 `ERR_ILLEGAL_PLAY` 与中文原因，选中保留可重选 |
| **结算** | 打完 39 墩 → 结算面板：闲家墩分、抠底/保底、底牌牌面、胜方、升几级（摘星 3N 级覆盖常规）、双方级别、积分、下局庄家；6 秒后自动开下一局（第二局直接进埋底，主花色沿用） |
| **断线重连** | 对局中关 Wi-Fi 再开 → 回原座位，手牌数恢复，出牌区恢复本墩已出牌，倒计时恢复 |
| **整场结束** | 有人打过 A → 回等待大厅并显示「本场结束：我方/对方 打过 A…（积分）」 |
| **wss 正确指纹（阶段 6）** | 地址 `wss://<IP>:8080` + 指纹 `pin.txt` 整串 + 昵称 → 「连接服务器」→ 进大厅显示「已连接 wss://…」；服务端日志出现 `conn.open` |
| **指纹错误 / 服务器换证书** | 指纹随便改一位 → 3 秒内红条「连不上服务器：证书指纹不匹配，已拒绝连接（服务器换了证书或指纹填错）」，按钮恢复「连接服务器」且**不再自动重连**；服务端日志**没有**这次 `conn.open` |
| **地址与证书 SAN 不符** | 证书只签了 `IP:127.0.0.1`，地址写 `wss://localhost:8080` → 红条「证书与服务器地址不匹配…」，不重连 |
| **release 包禁明文** | release 包地址填 `ws://<IP>:8080` → 红条「当前安装包不允许明文连接，请改用 wss:// 并填写证书指纹」 |
| **断网可重连** | 飞行模式/关 Wi-Fi → 显示「第 N 次重连…」按 1/2/4/8/15 秒退避；恢复网络自动回原座位 |
| 手牌隔离 | 任意一台的公告与屏幕都看不到别人的具体牌面 |

## 9. 已知限制（0.6.3 时点）

1. **release 0.6.3 已在 BlueStacks 5 China 模拟器上单人 + 3 个内置机器人公网打满前两局并开启第 3 局（含自动续局与手动立即开下一局）**：`dist/datong-huolong-0.6.3-release.apk`。真机（三星 S20）本轮 USB ADB 离线，0.6.3 尚未在 S20 上安装确认；刘海/手势条避让、输入法遮挡仍要等真机复测。
2. **语音播报**：使用系统 `TextToSpeech`，BlueStacks Pie64 无 TTS 引擎，只验证了开关、持久化与失败静默降级；实际中文发声需在装有中文 TTS 语音包的真机验证（未装引擎时不崩溃，仅无声音）。
3. **提示出牌**：只按规则生成合法候选（单张/对子/三张）并按“省牌优先”排序，不做胜率或对手手牌推断；同牌型多候选时请连点「提示」循环；提示选中后仍由服务端权威校验。
4. **邀请好友**：复制为本地剪贴板文本、分享走系统分享面板（微信/QQ 等由用户自行选择），不依赖任何第三方 SDK；不含 APK 下载链接，内测包需另行私下发送。房间密码只在内存中保留，离开房间即清空。
5. 自动玩家 driver 已适配 `USE_HINT` 走提示出牌（两局 76 次）；对子/三张/毙牌/反主仍以单测覆盖为主。
6. 传输：release 包仅 `wss://` + 自签证书指纹固定；`ws://` 明文只存在于 debug 包内网调试。没有走正规 CA 证书（无域名）。
7. 0.6.3 的提示文案优先级小修（当有禁用原因时优先显示真实原因）已包含在最终包中，但整局 E2E 使用的是首个 0.6.3 构建，最终包重装到蓝叠后未重跑整局。
8. 上一轮产品建议中的「机器人难度分层、快捷语、内测埋点反馈页」等尚未实现；0.6.3 已实现邀请复制/系统分享和结算页「立即开始下一局」。
9. 签名材料 `android/keystore/huolong-release.jks` 与 `android/keystore.properties`（含明文密码）**只在本机**：丢了就不能给已装用户升级同签名包，请离线备份并保密。
