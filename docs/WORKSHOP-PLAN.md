# Steam 创意工坊：调研与整合计划（2026-12-30）

## 原版 Port17 已内置的东西（我们的仓库里就有）
- `workshop/` 源码：`WorkshopWindow.cs`（窗口）、`Downloads.cs`、`Session.cs`（Steam 登录/匿名）、`Updates.cs`（已装 mod 更新检查）。
- 运行文件在手机的 `game/workshop/`：`PortWorkshop.dll`、`SteamKit2.dll`、`protobuf-net*.dll`、`ZstdSharp.dll`、`System.IO.Hashing.dll`、`QRCoder.dll`（约 8 MB，已随安装包部署）。
- 加载方式：`mobile/WorkshopLoader.cs` 用独立 `AssemblyLoadContext` 加载 `PortWorkshop.Entry`（不会和 mod 自带的 SteamKit 冲突）。
- 入口：游戏内「模组页 → 导入Mod… → 从 Steam 创意工坊下载」；主菜单的更新提示（`UpdateNotice.cs`）在有已记住的登录时每天检查一次，有更新就在主菜单显示按钮（打开工坊窗口并勾上这些 mod）；选项里可关（`mobile.txt workshopUpdates=0`）。
- 说明：工坊支持匿名下载公开条目（如需订阅/合集等则要 Steam 登录），登录会记住（Session）。

## 另一个改版（RimeGua，包名 .custom）的做法（从 classes.dex 观察）
- 它在启动器里做了完整的工坊标签页：`TAB_WORKSHOP`、`WorkshopService.java`、`WorkshopService` 独立进程 `:workshop`、`PortWorkshopHost.dll`，
  `LauncherBackend$WorkshopItemInfo / WorkshopPublicMeta / WorkshopStateSnapshot`，队列适配器（WorkshopQueueAdapter）、
  过滤 chips、缩略图缓存、更新数统计、代理设置等。启动器直接和工坊宿主通信。
- 说明：体量很大，需要在启动器（Java）里实现 Steam 协议或其宿主桥接。

## 开源参考：Apricityx/WorkshopAndroidDownloader（200★，Kotlin/Compose）
- 独立的安卓工坊下载器：浏览游戏、查看物品详情；**公开条目可匿名下载**，支持登录 Steam 账号；API 31+。
- 模块：`steam-protocol/`、`workshop-core/`（协议与下载核心），`app` 为 Compose UI。（可参考它们的公开下载 URL 做法/协议实现思路，注意遵守各自许可。）

## 我们的整合阶梯
1. **（本次已做）启动器入口**：模组页「导入模组」弹窗新增第三个金色大按钮「Steam 创意工坊（会打开游戏）」→ 写 `game/openworkshop.txt` 并启动游戏；
   `PortMobile` 的 `UpdateNotice.OnFrame` 在主菜单起来后读该文件 → 删除 → `WorkshopLoader.Open()` 弹工坊窗口。
   （不用改 native；如游戏没读到标记，下次启动只会多弹一次工坊窗口。）
2. **（下一步）** 模组页直接露出「创意工坊」按钮 + 已装工坊 mod 的更新数（需要能读更新状态，可让 PortMobile 写个 `game/workshop-updates.txt` 或从启动器调游戏）；
   游戏内模组页底部另加「创意工坊…」独立按钮（现在是藏在 导入Mod… 里）。
3. **（长期）** 启动器自己的工坊浏览/队列 UI（像 RimeGua）——需要协议层（可参考 WorkshopOnAndroid 的 steam-protocol/workshop-core 思路），
   或让 PortMobile 代理（PortWorkshopHost 方案）。工作量最大，等前两步稳定后再评估。

## 注意
- 工坊下载/更新会写 `game/Mods/`，与「导入模组」共用同一套 ModImport 流程（packageId 去重、文件夹命名等）。
- 隐私/合规：Steam 登录凭据只留在本机工坊数据里，不进仓库；公开下载走匿名，不依赖账号。
