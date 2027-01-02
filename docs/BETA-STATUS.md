# Port17: RimDuck — Beta 进度与交接（2027-01-02）

## 版本状态
- 版本号冻结：**versionCode 202 / versionName 0.2.2**（beta 阶段不换；全部做完后先找用户确认再换）。
- 最近一次可安装包（dist）：`Port17-RimDuck-v0.2.2.apk`
  - SHA-256 `c73f4742eeb2ac825ebb79b52be7e5078f8be46e5a8400b0db8544bac77e3912`
  - 大小约 61.86 MB（含 SQLite 原生库 2 份）
- 工作底包：`port17-launcher-workbench-1205.apk`（可能需要同步为最新构建）。

## 已加入的功能（本轮/最近几轮）
1. 模组拖动：按住约 CD（默认 0.1s，设置可调）再拖；快速滑仍翻页；单击不打开详情；双击启停；边缘自动滚动；修复“只能拖一次”。
2. 回退/前进：长按可按「全部 / 只启停 / 只移动」回退；保持当前滚动位置。
3. 各页「设置」：主页全部（分组折叠）+ 各子页本页设置；已加入真实设置：
   - 启动器界面大小 / 方向 / PortWindowing 窗口适配；
   - 拖动启动延迟（拖动 CD）；
   - 模组大图标；
   - 游戏界面缩放 uiScale；
   - HUD 全局缩放 hudGlobal；
   - 帧率上限 frameRate + 性能取舍 schedule；
   - 检查缺失前置；
   - 模组备份 / 回滚。
4. 工坊：
   - 搜索 URL 带 `l=schinese&numperpage=30`，关键词搜索强制「热门 + 全部时间」（照参考下载器行为）；
   - 过滤无效 publishedfileid 0，修复详情/图片/版本标签消失；
   - 时间筛选仅对热门生效；新增「今日」；
   - 筛选区默认收起，点「筛选 ▾」展开；新增「详情：标签筛选（1.7/1.6/1.5/1.4/1.3/1.2 多选）」；
   - 下载完成后若缺前置：弹窗列出缺失 packageId，可「一键下载前置」（工坊搜索第一条 → 确认后加入下载队列）或「去工坊搜索」；
   - 下载/更新前自动备份模组到 `game/ModBackups/`（每个保留最近 3 份），设置里可回滚。
5. 移植层/群友项：
   - 加入 `0PrepatcherAPI.dll`（Zetrith.Prepatcher 1.2.0，MIT）到 payload、更新 DLL 列表与 game 目录；
   - 加入 SQLite 原生库：`lib/arm64-v8a/libe_sqlite3.so`、`libsqlite3.so`（SQLitePCLRaw 的 arm64 库，公开领域；APK + game 目录）；
   - 5041 ASTC 图集/贴图缓存修复：移植 RimeGua 1.3 `AstcCache.cs` + 更新 `Astc.cs`，重新编译 PortHooks（5041 refs）；
   - mipmap 警告过滤：`hooks/LogFilter.cs` 对 `Verse.Log.Warning` 里含 `reduced mipmap count`/`non-power-of-two dimensions` 的消息返回 false；
   - 当前 payload `0Harmony.dll` 为 **3.0.0.0**（含 ValidateStack）；官方稳定版 2.4.3、3.x 仍为 rc，暂未盲升；
   - 许可/致谢：加入 `Zetrith-Prepatcher-MIT.txt`、`SQLite-NOTICE.txt`，About 文本同步。
6. 搜索修复要点（参考 Apricityx/WorkshopAndroidDownloader）：
   - `l=schinese` 使中文关键词能匹配本地化标题；
   - 搜索强制热门+全部时间；
   - 时间窗口仅 trend 生效；排序/时间标签视觉同步；
   - HTML 解析过滤短 ID；详情批量接口恢复正常。

## 尚未完成（按优先级）
1. **局外导入新版本**：`MainActivity.prepareGame()` 依赖 SAF 选择器、ImportService、GameService、SetupService 与 onActivityResult；需要新写导入 Activity（或在启动器侧复制 pick/copy/runSetup 流程），目前尚未实现；ReimportActivity 仍走游戏内宿主。
2. **Steam 加速**：参考 RimeGua 的本地 CM/CDN 探测、WS-443 优先/TCP 回退、游客/个人会话隔离；需要 workshop host（SteamKit Session.cs）改造与设置；尚未实现。
3. **完整设置页**：HUD 分区细项、更多 GC/显存等；已做上述真实项。
4. 群友项：UnityStubs hideFlags 真正实现（目前仍 Stub!）；Harmony 3.0.4 是否需要升级待定；mipmap 过滤需实测（若原生日志绕开 Verse.Log 需换拦截点）。
5. 主题引擎/美化包：用户准备 3～4 套（“肥鱼”等），尚未做主题加载/导入/切换；仅写了素材要求。
6. 其他原待办：社区规则库/observed 内置、离线预编译、性能调度更细项、日志导出入口已有 shareLogs、AI 等功能维护。

## 构建/部署速查
- Launcher 编译：`javac ... -cp /tmp/jct101:/tmp/wsproj/kcls13 -d /tmp/jctNNN LauncherActivity.java`
- 清空旧 Launcher 内类再打 jar：仅保留 jct101 的非 LauncherActivity* 类 + 新 jctNNN 全部类；**不能只覆盖主类！**（曾因此闪退）
- d8 输入：launcher jar + `/tmp/wsproj/wsclasses.jar` + DOTNET_DEX + kotlin/coroutines/serialization/okhttp/okio/protobuf/xz/zstd 等 jar（见历史命令）。
- 组装脚本 `/tmp/mkrelease.py` 当前做了：
  - manifest/resources 用 `/tmp/hostbuild/unsigned5.apk`；
  - assets/payload.zip 注入 `0PrepatcherAPI.dll` 与最新 `build-test/PortHooks.dll`；
  - 添加 `lib/arm64-v8a/libe_sqlite3.so`、`libsqlite3.so`；
  - 添加 `Zetrith-Prepatcher-MIT.txt`、`SQLite-NOTICE.txt` 许可文件；
  - classes.dex；
  - 输出 `/tmp/wsdex/release-022-merged0.apk`。
- align：`build-test/align-apk.py`（base/classes.dex/out）；签名 `signing/port17-launcher.p12`（alias port17，密码在 password.txt）。
- PortHooks 编译：`build-test/build-PortHooks-5041.sh`（已加入 AstcCache.cs、LogFilter.cs）；产物 `build-test/PortHooks.dll`。
- 手机安装：`cp` 到 `/data/local/tmp/p17r.apk`，Shizuku `pm install -r -d`；并把 `PortHooks.dll`（或其它 DLL）复制到 `/sdcard/Android/data/com.local.waylith.port/files/game/`。
- 注意：内存紧张时 javac/d8/apksigner 常被 LMK SIGKILL；需重试。写文件前若用 Python 易被 OOM 杀掉，重试即可。
