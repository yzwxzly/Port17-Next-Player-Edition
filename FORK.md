# Port17 Next —— 本 Fork 说明

Fork 自 [samilry/rimworld-android-port](https://github.com/samilry/rimworld-android-port)（MIT）。
在 Android 手机上（proot Ubuntu）**只重编两样东西**，不动 APK 的原生库与资源：

- `PortMobile.dll`：`mobile/*.cs`（游戏内逻辑）
- `classes.dex`：`host/java/com/local/waylith/port/*.java`（启动器 `LauncherActivity` 与 `MainActivity`）

许可证与致谢见 `LICENSE`、`docs/CREDITS.md`、`docs/THIRD-PARTY-NOTICES.md`。

## 本 Fork 新增/改动（2026-12）

### 启动器（`LauncherActivity.java`）
- 模组页：已启用 / 未启用分页；**批量管理**（未启用页只有「启用」；已启用页「禁用 / 删除」）；**拖动排序**、智能排序、快照、导入模组；依赖 / 健康检查、重名与冲突标记、DLC 开关
- 模组详情：图标、简介、**支持版本只保留一份**（绿色 pill，只显示数字，如 `1.2 / 1.3 / …`）、需先/需后加载、目录、复制 ID、About.xml
- 主页：**性能优化模组**自动识别（Prepatcher / RocketMan / Faster Game Loading 等，开启时插到 **Core 之前**）；界面缩放（写 `mobile.txt` 的 `uiScale`）与预览；**HUD 分区缩放**入口
- **启动器界面大小**（uiDp 缩放）与**横竖屏切换**（pref `launcher/uiOrient`）
- 虚拟按键：边框 / 鼠标贴纸图片导入（PNG 九宫格 / 贴纸）、布局预览、按键编辑
- 工具页：3 个页签 + 自定义优先度排序；PNG → DDS 工具；**数据迁移 / 备份**
- AI 页：OpenAI 兼容接口（DeepSeek / 硅基流动 / OpenAI / Claude / 通用），按供应商过滤模型、模型预设、术语词典；扫描缺失词条 → 批量翻译（写 `Languages/ChineseSimplified/Port17_AI_*.xml`）、译文精修、AI 排序、**红字排错**（含**离线归因**：不调 AI，直接扫 `Player.log` 里的 Exception 并按模组名字 / packageId / DLL 归因）
- 测试连接：**不弹窗**，结果显示在接口卡下方状态行（成功绿字 / 失败红字）
- 日志：`Port17.log`（`[mobile] input:` / `[mobile] cursor sticker:` 等）

### 游戏内（`mobile/`）
- 内置虚拟按键（端口自 VirtualPad 1.3.0，MIT）：边框 / 贴纸、鼠标模式、按键滚轮、双指缩放、拖动编辑
- **键鼠检测后自动隐藏虚拟按键**（`InputMode.AutoBoth`；`keepOnWithMouse` 可保留）
- 屏幕 / **HUD 分区缩放**（`HudZones.cs`、`portui.txt`）
- **局内悬浮窗 P17**（`OverlayMenu.cs`）：可拖动（位置存 `portui.txt`）；面板：界面 / HUD 缩放…、调整按键…、AI 红字排错、虚拟按键：开 / 关、查看日志、返回主菜单、收起
- 局内 AI 红字排错（`AiHelp.cs`，读 `game/ai.txt`）
- 鼠标贴纸：虚拟鼠标模式显示贴纸（`PadRender.DrawCursor`）
- 说明：`PointerBridge.cs` 与 `CursorSticker.cs` 是「指针捕获（requestPointerCapture）」实验的残留。
  本移植是 `NativeActivity`（输入走原生 `AInputQueue`），捕获后的相对位移事件 Java 收不到，此路线已禁用
  （`MainActivity.wantPointerCapture()` 恒为 false）；物理鼠标时只显示系统指针（`PadConfig.cursorOnMouse` 默认 false）。

### 安全 / 隐私
- AI 的 API Key 只存在本机 `SharedPreferences`，不写进仓库与日志；`game/ai.txt` 只放给游戏内用的接口配置。
- 仓库**不包含**：游戏本体与素材、编译产物（APK/DLL）、签名密钥、玩家存档与配置。

## 构建（手机 proot Ubuntu）
上游见 `BUILDING.md`；本 Fork 的脚本在 `tools/`（路径按你机器改）：
1. `PortMobile.dll`：`dotnet <csc.dll> … mobile/*.cs`（.NET 10；引用 refs 见 `tools/build-PortMobile.sh`）
2. `classes.dex`：`javac -source 8 -target 8 -bootclasspath android.jar` → `d8`（`classes.jar` + `DOTNET_DEX`）
   → `python3 tools/align-apk.py <base.apk> classes.dex merged.apk` → `apksigner sign`
3. 把 `PortMobile.dll` 放到 `Android/data/com.local.waylith.port/files/game/`，用 `adb install -r` 装重打包的启动器。
