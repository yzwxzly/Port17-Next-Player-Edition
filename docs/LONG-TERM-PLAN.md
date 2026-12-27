# Port17 Next 长期计划（2026-12-27 群友反馈整理）

> 不着急做；按优先级/精力慢慢来。主题：**美化包 / 模组更新 / 性能调优 / 其它扩展**。

## 1. 美化包（主题系统）
- 主题包结构：`game/themes/<主题名>/` + `theme.json`（配色表）+ 图片（背景、标题 logo、卡片/按钮九宫格、图标）；
- 启动器「工具 → 游戏相关」列出主题切换（默认：泰南风金）；
- 素材方向：肥鱼 / 预想的 OC 皮肤包（之后用户手绘/精修）；截图不放进公开仓库；
- 可先把「配色表驱动 + 换文件夹换皮」的骨架做出来。

## 2. 模组更新（创意工坊下载器，重在更新）
- 结论：内置工坊下载器（浏览/安装整套）意义不大、也不好用；**最有价值的是"更新已安装的模组"**。
- 方向 A（轻量）：按模组的 packageId / 创意工坊 id，查 Steam Workshop 的更新时间（Steam Web API `GetPublishedFileDetails`）→ 发现更新 → 下载 zip 覆盖 `game/Mods/`。
  - 需要：`About/About.xml` 里的 `modVersion` / `steamWorkshopUrl`（`steam://url/CommunityFilePage/<id>`）或 `WorkshopId` 字段；
  - 账号/鉴权：公开 Workshop 文件可直接经由 `steamcmd +workshop_download_item`（需 Steam 账号）或第三方镜像；未登录的下载渠道需评估合规/可用性。
- 方向 B：手动「更新包」——群里/自己放 zip，启动器「导入模组」已支持 zip 覆盖；可加「检查本地 zip 更新」。
- 先做只读检查（有无更新 + 链接），下载/覆盖为第二步；失败不影响现有模组。

## 3. 性能调优（把选择权交给玩家）
- 参考 RimeGua 控制中心的「性能/游戏设置」：把现有与新增调优项集中成一个面板，带推荐值与说明：
  - 现有：虚拟按键设置（相机平移 panMode、shiftBoost、缩放速度 zoomSpeed、双指缩放 pinchZoom、tapClicks、世界地图比例 worldProportional…）；
  - 可增：帧率上限 / 垂直同步、渲染分辨率/缩放、GC 行为、后台保活、启动参数（如 DOTNET 环境变量、UI 缩放、字体/贴图缓存），以及「性能优化模组」卡已有（Prepatcher/RocketMan/FasterGameLoading…）。
- 做**推荐性能优化模组清单**（启动器「性能优化模组」卡 + 说明）：
  - Faster Game Loading - Continued（加载快，已装过）
  - RocketMan / RocketMan Lite（逻辑性能）
  - Performance Optimizer / Performance Fish（视兼容性）
  - MissileGirl（帧率/渲染，手机端常见）
  - 说明：不打包进仓库；名单 + 说明 + 链接；安装包放群文件/让玩家自取。
- 目标：手机端 RimWorld 性能很吃紧 → 多给玩家可选、可解释的调优项 = 百利无一害。

## 4. 其它扩展（不急）
- 规则中心：`.rml`（RimSort savedModList，工具页已有「导入 .rml 到草稿」）、自定义规则跨设备导出/分享；
- 悬浮窗扩展（局内 P17 面板）与美化一起做；
- UI/交互抛光（弹窗返回上一层统一、泰南风覆盖剩余弹窗）；
- 可能的 RimTalk/局外功能：需要单独评估（依赖存档+自己的 AI，不"融模组"）。

## 现状（已完成，截至 2026-12-27）
- 启动器：模组工作台（批量/拖动排序/长按移动/快照/性能卡/状态图标）、规则中心（内置开关/自定义规则/社区规则导入）、AI 工具（汉化/排错/AI 排序 + 记录）、泰南风弹窗、界面大小与横竖屏、数据目录；
- APK：aapt2 五档图标 + 「Port17: RimDuck」名字 + 启动器初始方向 unspecified；
- 开源：https://github.com/yzwxzly/Port17-Next-Player-Edition （MIT 保留、无游戏素材/APK/密钥）。
