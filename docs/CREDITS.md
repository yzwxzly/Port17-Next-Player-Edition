# 致谢与来源 / Credits & Sources

Port17 Next（Port17 启动器改版）基于以下项目与思路。**凡是借鉴思路/格式而非复制代码的，在此逐条说明**。

## 直接使用的开源项目

| 项目 | 许可 | 用到的内容 |
|---|---|---|
| [samilry/rimworld-android-port](https://github.com/samilry/rimworld-android-port)（Port17） | MIT | 上游移植层：Android 宿主、.NET 10 CoreCLR 兼容、Waylith 引擎适配、PortHooks / PortMobile / PortSetup / PortWorkshop。本仓库是它的 Fork（保留 `LICENSE` 与版权声明） |
| [VirtualPad](https://github.com/yzwxzly/VirtualPad) 1.3.0 | MIT | 游戏内置虚拟按键（`port-src/mobile/Pad*.cs`：Pad / PadControl / PadRender / PadSettingsWindow / PadText / PadKeymap 等由此移植） |

## 借鉴了思路 / 格式 / 交互（未复制代码）

| 项目 | 许可 | 借鉴了什么 | 我们没有做什么 |
|---|---|---|---|
| [RimSort](https://github.com/RimSort/RimSort) & [Community-Rules-Database](https://github.com/RimSort/Community-Rules-Database) | GPL-3.0 / 规则库 | `.rml` 模组排序文件格式、社区排序规则的标准与概念 | **没有复制或链接 RimSort 的代码**（GPL），只使用同一种文件格式 |
| [RimCrow](https://github.com/Inky-Feather/RimCrow) | MIT | 模组管理器的交互（分组/标签/批量、依赖高亮、保存前检查）、贴图优化（DDS/ZSTD）思路、AI 日志诊断思路 | 未复制其代码；界面与实现均为自写 |
| [RimWorld-Auto-AI-Translation-Core](https://github.com/as5611198/RimWorld-Auto-AI-Translation-Core)（简中自动化: One 模组的核心） | 见其仓库 | AI 汉化思路：扫描模组词条缺失 → 批量调用 OpenAI 兼容接口 → 写回语言文件；术语词典 | 未复制其代码；启动器里的「智能汉化 / 译文精读与术语」为自行实现（Java），与 One 的「游戏内翻译」互不依赖 |
| RimeGua 控制中心（非开源改版） | 无 | 交互参考：界面与 HUD 大小页（全局 UI 5 档缩放 + HUD 分区缩放 + 同步开关）、快照（模组排序预设，命名/载入）的呈现方式 | **未使用其任何代码或资源**（该改版没有公开源码）；相关功能是在 Port17 上游基础上自行编写的 |
| [RimArcho](https://github.com/ToumanLin/RimArcho) | 见其仓库 | 模组排序语料 / 规则思路 | 未复制其代码 |
| RimDroid（udarmolota/RimDroid） | MIT | 「数据迁移」里兼容它的 Mods / Saves / Config 目录结构 | 未复制其代码 |

## 其它说明

- 游戏内 HUD 分区缩放（`port-src/mobile/HudZones.cs`）与全局 UI 缩放读数（上游 `Fit.cs` 已有 `UiScale` 的 mobile.txt 机制）均为自行实现。
- 启动器里 AI 使用的提示词、术语词典、排序提示均为本项目自写；接口为通用的 OpenAI 兼容 Chat Completions 格式。
- RimWorld 为 Ludeon Studios Inc. 的商标与版权作品；本项目为爱好者非官方移植改版，与 Ludeon Studios 无关，未经其认可，不含游戏本体与任何官方素材。运行需要玩家自己拥有的正版游戏。

如认为某处未注明到位，欢迎指出，我们会修正。

- **Apricityx/WorkshopAndroidDownloader**（Apache-2.0）：内置工坊的 Steam 协议与下载核心（steam-protocol / workshop-core）被编译进启动器，用于「游戏外工坊」对话框；不是复制其 UI 代码。
