# Port17 Next（Port17 启动器改版）

RimWorld 1.7 安卓移植（[samilry/rimworld-android-port](https://github.com/samilry/rimworld-android-port)，MIT）的**非官方 Fork / 改版**：在原移植层基础上加了一个功能完整的**原生启动器**和一批游戏内增强。

> 非官方爱好者项目，与 Ludeon Studios、Valve 无关，也未经其认可。本仓库**不含 RimWorld 的任何游戏文件、素材或二进制**；运行需要你自己拥有的正版 RimWorld 1.7。
> 正式安装包不挂在仓库里——按本 README 自己构建；群里的成品包见发布说明。

**作者与分工**：本项目由用户（作者）与 DeepSeek 共同完成——**全部代码工作由 DeepSeek 负责，全部实机测试由作者负责**。

**当前版本：2.0**（versionCode 2000，适配 1.7.5041；beta 0.2.2 之后的稳定整理版）。

---

## 功能一览

### 启动器（原生 Java Activity，纯代码 UI、无 res/）
底栏四页：**主页 / 模组 / 工具 / AI**

- **主页**：当前实例（游戏版本 + 适配范围 `1.7.4982 – 1.7.5041`，超出范围显示黄三角「?」/ 红三角「!」）；模组 / 存档 / 可用内存（用量进度条，越少越长越红）/ 启动前检查；启动准备与性能（性能模组开关：Performance Fish / Prepatcher / Fishery / RocketMan）；虚拟按键小预览。
- **模组页**：
  - 已启用 / 未启用分段、全部 / 异常 / 含 DLL 筛选、搜索、每行图标（可选小图 `About/ModIcon.png` / 大图 `Preview.png`）、版本标签（官方 / 1.7 绿 / 1.6 黄 / 更低红 / 未标）；
  - 单击查看**模组详情**（大图、标签、简介、作者、支持版本、前置模组缺的标红「!」、不兼容标黄三角「!」、需后加载/需先加载/强制*、复制 ID、About.xml、目录）；
  - **拖动排序**（长按 ☰ 拖到位置；或点 `#序号` 拎起、再点另一个序号放下）、☰ 菜单（上移/下移/移到最前/详情）；
  - **智能排序**（官方 → Harmony → 依赖/loadAfter/loadBefore/force*；不把 Core 硬钉在第一位，保留了用户手动放在 Core 前的模组，Core 前优先的模组可排到 Core 前面）；
  - **批量管理**（多选 → 启用 / 禁用 / 删除）；**导入模组**（多选 zip，一个 zip 可含多个模组；或整个文件夹导入）；**快照 = 模组排序预设**（可命名 / 重命名 / 载入草稿 / 写入游戏 / 删除 / 读取游戏内排序 / 保存到游戏内）；「保存并打开游戏」= 保存 ModsConfig 并启动。
- **工具页**：
  - 快照（模组排序预设，见上）；
  - 模组排序文件 **RML**：导出为游戏原生 `savedModList` `.rml` 文件，或直接存到 `ModLists/`（游戏内「模组」页的载入列表能看到）；导入 `.rml` 到草稿（也兼容 RimSort `<Mods>` / ModsConfig）；
  - **存档**：导出全部存档 zip / **导出单个存档 (.rws)** / 导入存档（zip / .rws）；
  - **模组数据**（CharacterEditor 人物、Xenotypes、RimTalk、`Config/Mod_*.xml` 等）：导出/导入 zip；
  - **界面缩放**（全局 UI 5 档：1.25 / 1.40 / 1.60 / 1.85 / 2.00x，写 `game/mobile.txt`）；
  - **HUD 分区缩放**（右下角角标 / 底部主菜单栏 / 左上资源列表 各 50%–150% +「右下角角标与信息同步缩放」开关，写 `game/portui.txt`）；
  - **数据迁移 / 备份**：导出用户数据 zip（模组+存档+配置+按键，不含游戏本体）/ 导入备份 zip（识别 port17 / RimeGua 的 files 结构、RimDroid 的 Mods/Saves/Config、本启动器导出的 zip）；
  - 数据目录（点一下复制路径）、关于与致谢。
- **AI 页**（可选；接口为 OpenAI 兼容 Chat Completions）：
  - 接口设置：深度求索 / 硅基流动 / 通用接口预设、URL、模型、Key、保存配置、测试连接、思考强度、每批条数（15 / 25 / 40）；
  - **智能汉化**：扫描模组缺失的简中词条（`Languages/English*` ↔ `Languages/ChineseSimplified*`），AI 分批翻译，写回 `Languages/ChineseSimplified/**/Port17_AI_*.xml`（进游戏生效）；清除译文；
  - **译文编辑**（译文精修与术语）：搜索（Key / 中文 / 英文 / 模组名）、按模组筛选、**术语词典**（`files/ai-terms.txt`，翻译时作为固定译名提供给 AI）、**+ 手动词条**、逐条改 / 删；
  - **红字排错**：读 `Logs/Player.log` + `Port17.log` 尾部，模式「只给建议 / 直接修改」，支持追问对话；
  - **AI 排序**：把已启用模组与依赖声明交给 AI 排加载顺序（写入草稿）。

### 游戏内增强（PortMobile.dll 等）
- **内置虚拟按键**（移植自 VirtualPad 1.3.0，MIT）：可自定义布局、方形/圆/圆角/多边形、颜色、摇杆、缩放键、状态条、鼠标左右键、按键盘；自定义 PNG 九宫格边框 / 状态条边框 / 鼠标贴纸；在**启动器里**编辑版面（横屏预览、吸附参考线、单键悬浮面板可拖动/四角缩放、模拟页十字与贴纸对齐、键盘布局选键）。
- **HUD 分区缩放**（HudZones.cs：右下角角标 / 底部主菜单栏 / 左上资源列表 / 同步开关，读 `game/portui.txt`）。
- 之前移植层已有的能力照旧（模组排序、模组导入/删除、错误归因 ConflictTag、CPU/GPU 计数器等）。

---

## 2.0 新增摘要

- **无游戏主页**：未导入游戏时主页显示「尚未添加游戏」+「添加游戏」，禁用游戏相关页面与设置；导入后自动刷新。
- **启动器内导入/重新导入游戏**：`GameImportActivity` 选 zip/文件夹 → 复制、识别、`SetupService` 准备；不进入游戏画面；存档/模组保留。
- **工坊**：Steam HTML 搜索（`l=schinese`、热门/全部时间、18 个官方筛选标签——版本/类型可折叠分组、`Mod/Translation/Scenario`）、标签按钮始终可见、旧小弹窗也能按标签搜索；合集订阅（`GetCollectionDetails` + 批量标题/简介/日期/图片；主窗口简介可展开、AI 翻译并缓存；详情可搜索/勾选/全选；点击模组进完整详情后返回合集并保留勾选；确认下载列表可折叠）；缺失前置检测与一键下载；更新前自动备份、备份回滚；Steam 直连加速开关与 CM 节点探测；代理同时作用于搜索/下载。
- **模组页**：长按 CD 拖动、边缘自动滚动、双击启停、拖拽/启停历史回退；缺失前置检查；模组备份/回滚。
- **工具/设置**：启动器界面/HUD 全局与分区缩放、帧率上限/性能取舍；设置中 UI 与性能分组可折叠；贴图显存排行/压缩对比（只读扫描 PNG + BC1/BC3 估算）；PNG→DDS 转换；本地/工坊前置检查、模组备份回滚、导入/导出存档、数据迁移。
- **AI**：模组简介与合集简介 AI 翻译（合集译文持久化在 `game/wsdesc/collection_<id>.txt`，可单条删除；模组译文在 `game/wsdesc/<id>.txt`）。
- **移植层/群友反馈**：0PrepatcherAPI、SQLite 原生库、1.7.5041 ASTC 缓存修复、mipmap 警告过滤、UnityStubs `set_hideFlags` 降级为空操作等。
- 许可/致谢：RimeGua、WorkshopAndroidDownloader、Prepatcher、SQLite、SteamKit2 等见 `CREDITS.md`、`THIRD-PARTY-NOTICES.md` 与 APK `assets/licenses/`。
- 主题/美化包与 Steam 云同步按作者要求暂停（云存档仅保留研究笔记）。

## 目录结构（本仓库）

| 路径 | 内容 |
|---|---|
| `port-src/` | 上游移植树 + 我们的改动（`port-src/mobile/*.cs` 含 `Pad*.cs`、`HudZones.cs`；`port-src/host/java/com/local/waylith/port/LauncherActivity.java` 等） |
| `build-test/` | 我们自己用来构建 / 打包的脚本与工具（`build-PortMobile.sh`、`build-Launcher.sh`、`align-apk.py`、`BuiltFor.cs` 等） |
| `*.md` | 计划、记录与参考（`NEXT-WEEK-PLAN.md`、`HANDOFF.md`、`OPEN-SOURCE-PLAN.md`、`RIMCROW-NOTES.md`、`RIMEGUA-*.md`、`DIFFERENTIATION.md`、`MIGRATION.md` 等） |

> 发布用的仓库可以只保留 `port-src/`（改动）+ `build-test/` + 文档；`dist/`（自己构建的 APK/DLL）、测试截图、签名 keystore 口令**不要**上传。

---

## 构建

两种路都行（上游 [`BUILDING.md`](port-src/BUILDING.md) 有完整流程）：

### A. 只重编 `PortMobile.dll`
需要 .NET 8 SDK、上游的引用程序集（`build-test/refs5028` 或 rimref 包）。

```bash
cd build-test
DOTNET_GCHeapHardLimit=0x14000000 DOTNET_TieredCompilation=0 \
  bash build-PortMobile.sh        # 产物：build-test/PortMobile.dll
```
- `build-PortMobile.sh` 里用 `BuiltFor.cs` 把“上游按哪个游戏版本做的”写进 DLL（当前 1.7.5028）；
- 把 `PortMobile.dll` 放到手机 `Android/data/com.local.waylith.port/files/game/PortMobile.dll`（覆盖前先停掉游戏）。

### B. 重打包启动器 APK
没有 res：只替换 `classes.dex` 并重新对齐签名。

准备：
- JDK 17；`android.jar`（Android SDK platform）；
- `r8.jar`（d8 用）；`apksigner.jar` + `apksig.jar`（或 Android build-tools 的 apksigner）；
- base APK（上游发布的 `port17-launcher-*.apk` 或本仓库 release；需要包含 `assets/payload.zip` 等，本项目不含）；
- **Dotnet DEX**：`libSystem.Security.Cryptography.Native.Android.dex`（来自 `dotnet-android-coreclr` 的 `runtimes/android-arm64/native/`）——缺了它启动器会闪退（DotnetProxyTrustManager）；
- 签名 keystore（自己生成即可；`signing/password.txt` 不入库）。

步骤（详见 `build-test/build-Launcher.sh`；本机用的简化脚本 `bl2.sh`）：
1. `javac -source 8 -target 8 -bootclasspath android.jar -d classes port-src/host/java/com/local/waylith/port/*.java`
2. `jar cf classes.jar -C classes .`
3. `java -cp r8.jar com.android.tools.r8.D8 --release --min-api 26 --lib android.jar --output dex classes.jar <dotnet dex>`
4. `python3 build-test/align-apk.py <base.apk> dex/classes.dex merged.apk`（把 base 的条目复制过去、把 classes.dex 换成新的并做 4 字节对齐）
5. `apksigner sign --ks <keystore> --out launcher-new.apk merged.apk`
6. 校验：zip 里有 `AndroidManifest.xml` 与 `classes.dex`；`apksigner verify` 通过。

### C. 完整合入
把 `port-src/` 当上游 `rimworld-android-port` 的 fork（保留上游 `LICENSE`），按上游 `BUILDING.md` 配置 .NET 8 / Android SDK / NDK 等构建整套。

---

## 致谢与来源

见 [`CREDITS.md`](CREDITS.md)。要点：

- **samilry/rimworld-android-port**（MIT）—— 上游移植；
- **VirtualPad 1.3.0**（MIT）—— 内置虚拟按键的移植来源；
- **RimSort & Community-Rules-Database** —— 模组排序规则与 RML 排序格式；
- **RimCrow**（MIT）—— 模组管理交互、贴图优化（DDS）思路；
- **简中自动化: One / RimWorld-Auto-AI-Translation-Core** —— AI 汉化思路（词条扫描、批量翻译、术语词典）；
- **RimeGua**（MIT）—— 界面/HUD/快照/Steam 登录/合集等交互参考，以及 1.7.5041 ASTC 缓存修复的移植（见 `CREDITS.md`）；云存档未采用；
- **Apricityx/WorkshopAndroidDownloader**（Apache-2.0）—— 工坊下载内核；
- **Zetrith.Prepatcher**（MIT）、**SQLitePCLRaw/SQLite**、**SteamKit2**（LGPL-2.1）等随附组件见 `THIRD-PARTY-NOTICES.md`；
- **RimArcho** —— 排序语料思路。

## 许可

MIT：根目录 `LICENSE`（保留上游 samilry 版权声明 + 本项目修改声明）与 `port-src/LICENSE`。第三方组件许可见 `THIRD-PARTY-NOTICES.md`、`CREDITS.md`、`port-src/host/licenses/`。

## 免责声明

RimWorld 为 Ludeon Studios Inc. 的商标与版权作品。本项目为爱好者非官方移植改版，与 Ludeon Studios 无关，也未经其认可；仓库不含游戏本体与任何官方素材。运行需要玩家自己拥有的正版游戏。
