# Steam 云存档：RimeGua 研究与 Port17 适配评估（2027-01-02）

## RimeGua 的做法（v1.3.10 源码）
- 源码位置：`workshop/SteamCloudTransport.cs`、`CloudCommands.cs`、`CloudSaves.cs`、`CloudSync.cs`；Java 端 `host/java/.../CloudSavesDialog.java`；文档 `docs/STEAM-CLOUD.md`。
- 连接：C# 主机里已有的 SteamKit2 **个人账号**连接；`Player.GetOwnedGames` 验证账号拥有 RimWorld（AppID 294100）。游客/未拥有不访问云。
- 协议：Steam Unified Messages 的 **Cloud** 服务：
  - 读：`GetAppFileChangelist`（全量清单）、`ClientFileDownload`（下载指令）；
  - 写：`BeginAppUploadBatch` → `BeginHTTPUpload` → HTTPS PUT → `CommitHTTPUpload` → `CompleteAppUploadBatchBlocking`，然后重新拉清单校验。
- 范围：只处理 `Saves/` 直接目录下的 `.rws`，单文件上限 512 MiB；只手动上传/下载，不自动同步；覆盖前本地备份；保留最近 30 条历史；不自动重试状态不明的写操作。
- 连接管理：复用与工坊相同的个人连接，但下载/公开请求继续走游客连接；不会在游戏进/退时自动读取或传输云文件。
- 声明：RimeGua 自己写明仅做过离线测试与构建校验，真机验收由用户做。

## Port17 现状与差距
- 启动器的工坊下载走 **Kotlin/Java 的 workshop-core**（`port17.workshop.Bridge`），不是 C#。
- 仓库里的 `port-src/workshop/`（`Session.cs`、`Downloads.cs`、`Updates.cs`、`WorkshopWindow.cs`）编译为 `PortWorkshop.dll`，按 build.sh 注释是由 `PortMobile` 的 WorkshopLoader **加载进游戏进程**的工坊窗口；它用 SteamKit2 3.4.0，有个人账号/游客会话。
- 因此要在启动器里做云同步，需要以下任一：
  1. 新增一个 **headless C# 主机进程**（类似 RimeGua 的 `PortWorkshopHost.dll`/`HEADLESS_WORKSHOP`），启动器通过 IPC 调它；要处理启动、登录、权限、manifest/命令协议、DLL 部署；
  2. 或在 Kotlin 的 steam-protocol 里实现 Cloud 协议（JavaSteam 也没有现成 Cloud 封装，工作量大）；
  3. 或把个人连接切换到 C# host，同时替换启动器工坊下载，风险最大。
- 结论：真正的 Steam 云同步可行，但不是一两轮能做完；最大工作是**托管新 headless host + 个人连接 + 云命令 + UI + 真机验收**。

## 建议的 MVP / 风险
- 只读 MVP：headless host + 个人登录 + `GetAppFileChangelist` + 云清单显示 + 下载单个 `.rws` 到本地临时文件；不写云。
- 第二阶段：上传/覆盖/备份/历史。
- 关键风险：账号拥有校验、Steam 登录与连接共享、跨进程 IPC 的生命周期、Android 进程被杀、上传写操作的幂等/未知状态、合规（只处理自己的存档，不绕过 DRM）。
- 测试：需要用户的个人 Steam 账号和真实存档；我这边只能做离线/接口级验证。

## 替代方案（若暂不做真云）
- 现有的本地存档备份/导出（zip）已可用；
- 可加 WebDAV / 局域网 / 手机存储导出，先解决“换机/误删”的主要痛点。
