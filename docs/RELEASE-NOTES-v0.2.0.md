# Port17: RimDuck v0.2.0 发布说明

- versionCode: **200**
- versionName: **0.2.0**
- 文件: `Port17-RimDuck-v0.2.0.apk`（58,186,425 字节）
- SHA-256: `e10a01c2c01096f0dd57478a47e611fc0c54dc1c67adb7d2dd280f4934a534eb`
- 目标: RimWorld 1.7 系列（移植层按 1.7.5041 构建，兼容 1.7.4982～5041 的接口核对；实际运行版本以你导入的正版游戏文件为准）

> ⚠️ 本 APK **不包含** RimWorld 游戏本体、DLC、游戏素材或任何第三方付费模组内容。
> 请使用你自己合法拥有的游戏文件（1.7 系列，建议 1.7.5005 或 1.7.5041）在启动器里导入。
> 本项目与 Ludeon Studios、Valve 没有任何关联或授权关系。RimWorld 是 Ludeon Studios 的版权/商标作品。

## 更新内容

### 1.7.5028～5041 兼容
- 移植层（`PortHooks` / `PortMobile` / `PortWindowing`）与宿主 `libglfw` 适配 1.7.5028+；
- `IWindow` 新增成员（`IsInFullscreenTransition`、`HasPresented`）与 `AdoptEncodedImage`（5036 的 3 参数 / 5041 的 4 参数）跨版本兼容；
- 新 `libglfw.so` 修复 `atexit` 符号缺失（Android bionic 无 `atexit`）。
- 宿主底包升级为上游 v2026.12.05 源码重建，恢复应用图标与 `Port17: RimDuck` 名称，补回 `PortToolsActivity` 与快捷方式。

### 模组页交互
- 拖动模式下需**按住约 0.33 秒**才进入拖动；直接滑动仍可正常翻页/滚动，不再互相抢手势；
- 拖动时靠近列表上下边缘会**自动上下滚动/翻页**（竖屏/横屏都支持），并持续更新高亮落点；
- 新增 **回退 / 前进**（撤销重做）按钮：记录双击启用/停用、拖动排序前的顺序（最多 40 步），撤销/重做后保持当前列表滚动位置，不跳回操作处。

### 设置与关于
- 主页右上角、模组页顶部、工具页顶部、AI 页顶部新增「设置」：
  - 主页显示**全部主要设置**（按分组折叠：外观与界面 / 模组与排序 / 工坊与下载 / AI 与翻译 / 存档与恢复 / 日志与工具），点分组标题展开；
  - 其他页面只显示本页相关设置，分组直接展开；弹窗有提示“本页只显示本页设置，主页才显示全部”；
- 重写「关于与致谢」：上游 Port17（samilry，MIT）、VirtualPad、RimeGua（MIT）等来源与借鉴思路致谢；第三方组件清单；非官方/无关联/不含游戏文件声明；
- 新增许可文件 `MIT.txt`、`BSD-3-Clause.txt`、`Port17-extra-components.txt` 并打包到 `assets/licenses/`（覆盖 Kotlin/Coroutines/Serialization、OkHttp/Okio、protobuf-javalite、SteamKit2 LGPL、QRCoder、ZstdSharp、System.IO.Hashing、xz/zstd 等）。

### 其他
- 模组导入：支持嵌套 ZIP、Windows/GBK 文件名（GB18030）、跳过同版本模组、进度对话框、按包内 `ModsConfig.xml`/`排序.txt` 排序、补齐缺失 packageId；
- 排序：新增默认排序（原版式）；`loadBefore Core` 模组（Harmony、Faster Game Loading 等）排在 Core 前；依赖匹配大小写不敏感；智能排序保护官方/Harmony 区块；
- 工具页新增「更新移植层 DLL（来自 APK）」「重新导入游戏」按钮；
- 修复启动器启动时先横屏再竖屏的问题（启动器不再在 manifest 固定横屏）；
- 修复新底包缺少应用图标/名称的问题。

## 已知限制
- 1.7.5028/5041 的实际启动仍需真机验证（本机只有 1.7.5005 数据）；若启动异常请附 `Port17.log`。
- “导入新版本”目前仍由宿主在游戏内完成（启动器只做入口）；纯启动器内导入尚在计划中。
- 工坊缺失前置检测/一键下载、模组回滚/历史版本、离线预编译、社区规则内置、美化包等尚未实现。

## 安装
1. 安装 APK（与之前同签名，可覆盖）。
2. 首次/换游戏数据时，在启动器里导入你自备的游戏文件；之后可在「工具」里「更新移植层 DLL（来自 APK）」。
3. 详细发布检查见仓库 `docs/RELEASE-CHECKLIST.md`（含 GitHub 2FA 步骤）。
