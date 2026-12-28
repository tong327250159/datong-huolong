# 大同攉龙 (Datong Huolong)

> 晋北特色四人扑克游戏 —— 单机离线版，AI 对战，大同方言语音播报

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Platform](https://img.shields.io/badge/Platform-Android%20%7C%20Web-blue.svg)](.)

## 🎮 在线试玩

**直接用浏览器打开就能玩（不需要装任何东西）：**

👉 [https://tong327250159.github.io/datong-huolong/](https://tong327250159.github.io/datong-huolong/)

手机浏览器、电脑浏览器都支持，建议横屏体验。

## 📱 下载 Android APK

前往 [Releases 页面](https://github.com/tong327250159/datong-huolong/releases) 下载最新 APK，安装到手机即可离线游玩。

## ✨ 游戏特色

- 🃏 **完整规则**：严格按大同本地传统玩法实现（3 副牌 162 张、亮主定庄、埋底抠底、摘星升级）
- 🤖 **AI 对手**：三家 AI 自动跟牌、垫牌、毙牌，带 beatRisk 概率估算
- 🎙️ **大同方言语音**：男女声两套大同本地方言口语音频，逐句播报
- 📊 **实时记牌器**：4 花色 × 13 点数网格，剩余张数一目了然
- 🎯 **智能提示**：一键推荐最优出牌
- 🔄 **横竖屏切换**：竖屏单手操作 / 横屏大屏对局
- 🀄 **纯单机无赌博**：不联网、无内购、无虚拟货币，纯娱乐

## 📜 规则速查

| 项目 | 规则 |
|---|---|
| 配置 | 4 人 3 副牌 162 张，每人 39 张，底牌 6 张 |
| 队伍 | 0/2 一队（庄家方），1/3 一队（闲家方） |
| 主牌 | 大王 > 小王 > 主级牌 > 副级牌 > 主2 > 副2 > 主花色牌（2 是常主） |
| 牌型 | 单张 / 对子（同点同花色）/ 三张（同点同花色） |
| 跟牌 | 首家花色必须跟同张数；没有则可毙（主牌）或垫牌 |
| 计分 | 5=5 分，10=10 分，K=10 分，全场 300 分 |
| 过线 | 闲家 ≥120 分 → 闲家胜换庄；<120 → 庄家方胜 |
| 抠底 | 闲家赢下最后一轮 → 底牌分 ×2 |
| 摘星 | 底牌有 N 个大王，赢方升 3N 级 |
| 级别 | 3→4→5→…→K→A，打过 A 算赢整场 |
| 速升回退 | 打 J/A 被闲家级牌抠底过线 → 庄家回退（J→3，A→J） |

## 🛠️ 技术栈

- 纯原生 HTML5 / CSS3 / JavaScript（无框架、无构建工具）
- WebView 打包为 Android APK（HBuilderX 云打包）
- 代码结构：
  - `engine.js` — 规则引擎（发牌/牌型/跟牌/比大小）
  - `ai.js` — AI 决策（首家/跟牌/beatRisk 概率估算）
  - `render.js` — DOM 渲染（牌桌/动画/记牌器）
  - `audio.js` — 语音播报
  - `app.js` — 主流程状态机

## 📂 项目结构

```
datong-huolong/
├── index.html          # 入口页面
├── style.css           # 样式
├── engine.js           # 规则引擎
├── ai.js               # AI
├── render.js           # 渲染
├── audio.js            # 语音
├── app.js              # 主流程
├── manifest.json       # HBuilderX 打包配置
├── assets/
│   ├── icon.jpg        # 应用图标
│   └── voice/          # 大同方言语音（cf/cm/df/dm 四套声线）
└── docs/               # 规则文档
```

## 🤝 贡献

欢迎提交 Issue 和 Pull Request，特别是：
- AI 策略优化
- 规则细节校准（我是按大同本地常见玩法实现的，如有偏差请指出）
- 新皮肤/新桌布

## 📄 许可证

[MIT](LICENSE) — 随便用，保留版权声明即可。

## 🙏 致谢

- 原 Kotlin/Compose 版本（豆包协助开发）作为规则参考
- 大同本地牌友提供的方言语音录制

---

**免责声明**：本应用为纯娱乐性质的单机扑克游戏，不涉及任何形式的赌博或真实货币交易。

---

## 📱 联机版（Android + Node 服务端）

本仓库同时收录 **四人联机版** 的完整源码（当前版本：Android `0.23.0` / 服务端 `0.13.0`）：

- [`android/`](android/) — Kotlin + Jetpack Compose 客户端（`versionCode 38`）：横竖屏牌桌、三套主题、记牌器、托管、局内语音消息、默认连接线上服务
- [`server/`](server/) — Node.js + TypeScript + `ws` + SQLite 服务端：规则引擎、房间/重连/托管、语音转发、TLS、Docker / Windows 部署脚本
- [`docs/`](docs/) — 规则冻结、通信协议、状态机、UI 复核与优化方案等文档
- [`tools/`](tools/) — 语音生成/裁剪、证书生成、备份恢复与迁移演练脚本

> 构建 Android 需要在本机配置 `android/keystore.properties` 签名文件（仓库不包含密钥）；服务端执行 `cd server && npm ci && npm run build` 即可本地构建。线上服务地址与证书指纹见 `android/app/src/main/java/com/datong/huolong/data/Prefs.kt`。
