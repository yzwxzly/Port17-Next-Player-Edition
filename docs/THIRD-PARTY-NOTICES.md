# 第三方组件与许可 / Third-Party Notices

本项目为公开的 MIT 开源项目。以下列出使用的第三方开源代码及许可；**凡是只借鉴思路/格式、未复制代码的，见 `CREDITS.md`**。

## 1. samilry/rimworld-android-port（Port17） —— MIT

- 来源：https://github.com/samilry/rimworld-android-port
- 许可：MIT（原文见本仓库 `port-src/LICENSE`，Copyright (c) 2026 samilry）
- 使用方式：本仓库的 `port-src/` 即其 Fork，保留原 `LICENSE` 与版权声明；`port-src/` 中未改动的文件仍属上游。
- MIT 要求：再分发时保留版权声明与许可文本即可；允许修改、合并、再发布（包括闭源），本项目按其要求保留声明并公开源码。

## 2. VirtualPad 1.3.0 —— MIT

- 来源：https://github.com/yzwxzly/VirtualPad
- 许可：MIT
- 使用方式：内置虚拟按键从 VirtualPad 1.3.0 移植（`port-src/mobile/Pad*.cs`，源文件头注释已注明 `Ported from VirtualPad 1.3.0 (MIT)`），改写 / 重写后的代码同样按 MIT 发布。
- 说明：如发布时需附带其完整 MIT 许可文本，请以上游仓库的 LICENSE 为准；本仓库保留文件头部的来源与许可注释。

## 3. 仅使用格式 / 思路，未包含其代码

| 项目 | 许可 | 说明 |
|---|---|---|
| RimSort / Community-Rules-Database | GPL-3.0 / 见仓库 | 只采用 `.rml` 排序文件格式概念与社区规则概念；**没有复制或链接其 GPL 代码**（本案中若复制 GPL 代码会要求整个作品 GPL，因此刻意不这样做） |
| RimCrow | MIT | 只借鉴交互与功能思路；未复制其代码（如以后复制，按 MIT 在该文件/文档标注） |
| RimWorld-Auto-AI-Translation-Core（简中自动化: One 的核心） | 见其仓库 | 只借鉴 AI 汉化思路（词条扫描、批量翻译、术语）；启动器汉化功能为自行实现 |
| RimeGua 控制中心 | 无公开源码 | 仅参考交互（界面/HUD 缩放、快照）；**未使用其任何代码或资源** |
| RimArcho | 见其仓库 | 仅参考排序语料思路 |
| RimDroid | MIT | 仅兼容其导出的 Mods / Saves / Config 目录结构 |

## 4. 未分发的内容（重要）

- **不包含** RimWorld 游戏本体、DLC、官方素材或任何 Ludeon 的二进制；用户需要自己拥有的正版游戏。
- **不包含** 其他改版（RimeGua 等）的代码/资源。
- 仓库不存放已构建的 APK / DLL / 签名密钥口令（见 `OPEN-SOURCE-PLAN.md`）；签名 keystore 由发布者自行保管。

## 5. 商标与免责声明

RimWorld 为 Ludeon Studios Inc. 的商标与版权作品。本项目是爱好者非官方移植改版，与 Ludeon Studios 无关，未经其认可或授权；不得声称官方或获得 Ludeon 认可。

---

> 如果你发现本仓库的某处归属标注有遗漏或错误，欢迎指出，我们会补充/更正。

## Apricityx/WorkshopAndroidDownloader (Apache-2.0)
npm? no: https://github.com/Apricityx/WorkshopAndroidDownloader — its :steam-protocol and :workshop-core Kotlin sources (with a small adapter) are compiled into the launcher dex for the outside-game Steam Workshop dialog. License: Apache License 2.0.
