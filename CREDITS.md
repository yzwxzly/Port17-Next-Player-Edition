# 致谢与来源 / Credits & Sources

Port17 Next（Port17: RimDuck）是 [samilry/rimworld-android-port](https://github.com/samilry/rimworld-android-port)（Port17，MIT）的非官方 Fork。**直接使用/移植了代码的组件逐一列出；只借鉴思路/格式、未复制代码的也单独说明。**

## 作者与分工

本项目由 **作者（实机测试）** 与 **DeepSeek（代码）** 共同完成：
- **DeepSeek**：负责全部代码工作（设计、编写、构建脚本等）；
- **作者**：负责全部实机测试、需求、验收与发布。
- 本项目为爱好者非官方项目，与 Ludeon Studios、Valve 无关。

## 直接使用/移植代码的开源项目

| 项目 | 许可 | 用到的内容 |
|---|---|---|
| [samilry/rimworld-android-port](https://github.com/samilry/rimworld-android-port)（Port17） | MIT | 上游移植层：Android 宿主、.NET 10 CoreCLR 兼容、Waylith 引擎适配、PortHooks / PortMobile / PortSetup / PortWorkshop。本仓库是它的 Fork，保留 `LICENSE` 与版权声明（`port-src/LICENSE`、根目录 `LICENSE`） |
| [VirtualPad](https://github.com/yzwxzly/VirtualPad) 1.3.0 | MIT | 游戏内置虚拟按键（`port-src/mobile/Pad*.cs` 由此移植，文件头已注明） |
| [RimeGua](https://github.com/buq77624-lgtm/RimeGua)（v1.3.x，现已开源） | MIT | 1.7.5041 ASTC 图集缓存修复：`port-src/hooks/Astc.cs`、`AstcCache.cs`（按 RimeGua 1.3 commit `104ae48` 移植/改写）；另借鉴界面、缩放、快照、Steam 登录选线、合集/队列等交互思路。云存档只做了研究，未采用其代码（见 `port-src/docs/STEAM-CLOUD-NOTES.md`） |
| [Apricityx/WorkshopAndroidDownloader](https://github.com/Apricityx/WorkshopAndroidDownloader) | Apache-2.0 | 工坊下载核心：其 `steam-protocol` / `workshop-core`（Kotlin）编进启动器，用于 CM/CDN 查询、详情、下载、UGC/直连下载；启用了搜索/标签/合集/代理/账号等自己的实现 |
| [Zetrith.Prepatcher](https://github.com/Zetrith/Prepatcher) 1.2.0 | MIT | 随 APK 的 `0PrepatcherAPI.dll`（NuGet 包提取，未改动） |
| SQLitePCLRaw.lib.e_sqlite3.android / SQLite | Apache-2.0 / Public Domain | `libe_sqlite3.so`（`libsqlite3.so` 同内容）随 APK，支持需要 SQLite 的模组 |
| [SteamKit2](https://github.com/SteamRE/SteamKit) 3.4.0 | LGPL-2.1-only | 仅供 C# 工坊宿主（`PortWorkshop.dll`，`port-src/workshop`）使用，未修改；许可与源码信息见 `host/licenses/SteamKit2-NOTICE.txt` 与 `LGPL-2.1.txt` |
| protobuf-net 3.2.56 / protobuf-net.Core | Apache-2.0 | C# 工坊宿主依赖（NuGet） |
| ZstdSharp.Port 0.8.7 | MIT | C# 工坊宿主依赖（NuGet） |
| QRCoder 1.8.1 | MIT | C# 工坊宿主登录二维码 |
| System.IO.Hashing 10.0.12 | MIT | C# 工坊宿主依赖 |
| Kotlin stdlib / kotlinx.coroutines / kotlinx.serialization / OkHttp / Okio | Apache-2.0 | 启动器 dex 内的工坊/网络依赖 |
| protobuf-javalite | BSD-3-Clause | 启动器 dex 内（工坊协议） |
| XZ for Java | Public Domain | 启动器 dex 内（工坊下载解压） |
| zstd-jni（classes） | BSD-2-Clause | 启动器 dex 内（工坊 zstd 解压） |
| .NET Android runtime | MIT | 随 APK 的加密 DEX 等运行时组件 |
| Harmony（0Harmony）、Mono.Cecil、MonoMod、.NET runtime | MIT | 上游移植层 payload 中随带；见 APK `assets/licenses/` |

完整许可文本在 `port-src/host/licenses/` 与 APK 内 `assets/licenses/`；另见 `THIRD-PARTY-NOTICES.md`。

## 借鉴思路 / 格式 / 交互（未复制代码）

| 项目 | 许可 | 借鉴了什么 | 说明 |
|---|---|---|---|
| [RimSort](https://github.com/RimSort/RimSort) & [Community-Rules-Database](https://github.com/RimSort/Community-Rules-Database) | GPL-3.0 / 规则库 | `.rml` 排序文件格式、社区排序规则概念 | **未复制或链接其代码**；规则库目前由用户导入，仓库未内置其数据 |
| [RimCrow](https://github.com/Inky-Feather/RimCrow) | MIT | 模组管理交互、DDS 贴图优化思路、AI 日志诊断思路 | 未复制其代码；实现为自写 |
| [RimWorld-Auto-AI-Translation-Core](https://github.com/as5611198/RimWorld-Auto-AI-Translation-Core)（One） | 见其仓库 | AI 汉化思路：词条扫描、批量翻译、术语词典 | 未复制其代码；启动器内汉化为自写 Java |
| [RimArcho](https://github.com/ToumanLin/RimArcho) | 见其仓库 | 排序语料/规则思路 | 未复制其代码 |
| [RimDroid](https://github.com/udarmolota/RimDroid) | MIT | 数据迁移兼容其 Mods / Saves / Config 目录结构 | 未复制其代码 |
| RimeGua 云存档方案 | MIT（RimeGua） | 只读研究其 SteamCloudTransport / CloudSaves / CloudCommands 设计，写入 `docs/STEAM-CLOUD-NOTES.md` | **未复制、未实现**；启动器没有 Steam 云同步功能 |

## 其它说明

- 游戏内 HUD 分区缩放（`port-src/mobile/HudZones.cs`）与全局 UI 缩放读数（上游 `Fit.cs` 的 mobile.txt 机制）为自行实现。
- 启动器 AI 使用的提示词、术语词典、排序提示、合集与标签界面均为本项目自写；接口为通用 OpenAI 兼容 Chat Completions 格式。
- RimWorld 为 Ludeon Studios Inc. 的商标与版权作品；本项目为爱好者非官方移植改版，与 Ludeon Studios 无关，未经其认可，不含游戏本体与任何官方素材。运行需要玩家自己拥有的正版游戏。

如认为某处未注明到位，欢迎指出，我们会修正。
