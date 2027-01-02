# 第三方组件与许可 / Third-Party Notices

本项目为 MIT 开源项目（根目录 `LICENSE`；上游 `port-src/LICENSE` 保留）。以下列出使用的第三方开源代码与许可；只借鉴思路/格式、未复制代码的见 `CREDITS.md`。

## 1. 直接使用 / 移植代码

| 组件 | 许可 | 用在哪 | 来源 |
|---|---|---|---|
| samilry/rimworld-android-port（Port17） | MIT | 上游移植层；本仓库为其 Fork | https://github.com/samilry/rimworld-android-port |
| VirtualPad 1.3.0 | MIT | 内置虚拟按键（`port-src/mobile/Pad*.cs`，文件头注明） | https://github.com/yzwxzly/VirtualPad |
| RimeGua 1.3.x | MIT | 1.7.5041 ASTC 缓存修复 `hooks/Astc.cs`/`AstcCache.cs`；另有交互/Steam/合集等思路参考 | https://github.com/buq77624-lgtm/RimeGua |
| Apricityx/WorkshopAndroidDownloader | Apache-2.0 | 工坊 `steam-protocol` / `workshop-core`（Kotlin，编进启动器） | https://github.com/Apricityx/WorkshopAndroidDownloader |
| Zetrith.Prepatcher 1.2.0 | MIT | APK 内 `0PrepatcherAPI.dll`（NuGet 提取） | https://github.com/Zetrith/Prepatcher |
| SQLitePCLRaw.lib.e_sqlite3.android | Apache-2.0（SQLite 本身 Public Domain） | `libe_sqlite3.so` / `libsqlite3.so` | https://github.com/ericsink/SQLitePCL.raw |
| SteamKit2 3.4.0 | LGPL-2.1-only | C# 工坊宿主（`port-src/workshop` 编译的 `PortWorkshop.dll`）；未修改 | https://github.com/SteamRE/SteamKit |
| protobuf-net 3.2.56 | Apache-2.0 | C# 工坊宿主依赖 | https://github.com/protobuf-net/protobuf-net |
| ZstdSharp.Port 0.8.7 | MIT | C# 工坊宿主依赖 | https://github.com/oleg-st/ZstdSharp |
| QRCoder 1.8.1 | MIT | C# 工坊宿主（登录二维码） | https://github.com/codebude/QRCoder |
| System.IO.Hashing 10.0.12 | MIT | C# 工坊宿主依赖 | https://github.com/dotnet/runtime |
| Kotlin stdlib / kotlinx.coroutines / kotlinx.serialization / OkHttp / Okio | Apache-2.0 | 启动器 dex（工坊/网络） | JetBrains / Square |
| protobuf-javalite | BSD-3-Clause | 启动器 dex（工坊协议） | https://github.com/protocolbuffers/protobuf |
| XZ for Java | Public Domain | 启动器 dex（工坊解压） | https://tukaani.org/xz/java.html |
| zstd-jni（classes） | BSD-2-Clause | 启动器 dex（工坊 zstd） | https://github.com/luben/zstd-jni |
| .NET Android runtime | MIT | 随 APK 的运行时 DEX 等 | https://github.com/dotnet/android |
| Harmony（0Harmony.dll）/ Mono.Cecil / MonoMod / .NET runtime | MIT | 上游 payload 随带 | 见 APK `assets/licenses/` |

各许可全文见 `port-src/host/licenses/`（随 APK 打包到 `assets/licenses/`）与上游仓库。LGPL 组件（SteamKit2）的许可与源码获取说明见 `SteamKit2-NOTICE.txt`。

## 2. 仅使用格式 / 思路，未包含其代码

| 项目 | 许可 | 说明 |
|---|---|---|
| RimSort / Community-Rules-Database | GPL-3.0 / 见仓库 | 只采用 `.rml` 格式与社区规则概念；没有复制或链接其 GPL 代码 |
| RimCrow | MIT | 只借鉴交互、DDS 贴图优化、AI 日志诊断思路 |
| RimWorld-Auto-AI-Translation-Core（One） | 见其仓库 | 只借鉴 AI 汉化思路；实现为自写 |
| RimArcho | 见其仓库 | 只借鉴排序语料思路 |
| RimDroid | MIT | 只兼容其 Mods / Saves / Config 目录结构 |
| RimeGua 云存档系统 | MIT（RimeGua） | 只读研究其 C# SteamKit2 Cloud 方案，记录于 `port-src/docs/STEAM-CLOUD-NOTES.md`；本项目未实现、未复制其云存档代码 |

## 3. 未分发的内容

- **不包含** RimWorld 游戏本体、DLC、官方素材或任何 Ludeon 的二进制；用户需要自己拥有的正版游戏。
- 不内置付费模组或第三方模组包；模组由用户从 Steam 创意工坊或作者许可渠道获取。
- 仓库不存放已构建 APK / DLL / 签名密钥口令（见 `.gitignore` 与 `OPEN-SOURCE-PLAN.md`）；APK 只作为 release 资产在群内/发布页分发。

## 4. 商标与免责声明

RimWorld 为 Ludeon Studios Inc. 的商标与版权作品；Valve、Steam、Steam 创意工坊为 Valve Corporation 的商标/服务。本项目是爱好者非官方移植改版，与 Ludeon Studios、Valve 无关，未经其认可或授权；不得声称官方或获得 Ludeon 认可。

---

> 如发现归属标注有遗漏或错误，欢迎指出，我们会补充/更正。
