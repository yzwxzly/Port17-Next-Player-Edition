# Port17: RimDuck 2.0 发布说明

**版本**：versionName 2.0 / versionCode 2000（上一版 0.2.2 / 202）
**适配**：RimWorld 1.7.5041（同 1.7.x 适配范围 1.7.4982–1.7.5041）
**APK**：`Port17-RimDuck-v2.0.apk`
**SHA-256**：`e983be02df0284db04ffc9bb0d031e5ccded082b29c2a6bcb51f01f91c39645b`

**作者与分工**：本项目由用户（作者）与 DeepSeek 共同完成——**全部代码工作由 DeepSeek 负责，全部实机测试由作者负责**。

> 本 APK 不含 RimWorld 游戏本体、DLC、游戏素材或任何付费模组；请用你合法拥有的 1.7 游戏文件在「重新导入游戏」里导入。
> 与 Ludeon Studios、Valve 无关联或授权。

## 2.0 主要变化

- 无游戏时的「尚未添加游戏 / 添加游戏」主页；游戏相关页面和设置随之禁用；导入后自动刷新。
- **启动器内导入/重新导入游戏**：选 zip/文件夹 → 复制识别 → `SetupService` 处理，不进入游戏画面；保留存档/模组。
- **工坊**：
  - 搜索走 Steam HTML（`l=schinese&numperpage=30`，关键词时强制热门+全部时间）；
  - 18 个官方标签全部支持，**版本/类型分组默认折叠**；全屏标签按钮常显，旧小弹窗也可按标签搜索；
  - 合集订阅：粘贴链接/`合集:ID`，`GetCollectionDetails` + 批量取标题/简介/日期/图片；主窗简介可展开、AI 翻译并**持久缓存**（`game/wsdesc/collection_<id>.txt`，可单条删除）；
  - 合集详情可搜索、勾选/全选/全不选、默认全选；删除可还原勾选；确认下载列表可折叠；
  - 点击模组（缩略图/行）进完整模组详情，含 AI 翻译、下载/更新；**返回回到合集详情且保留勾选**；
  - 缺失前置检测与一键下载；更新前自动备份 + 模组备份/回滚；
  - Steam 直连加速开关、CM 节点探测（诊断）；代理对搜索/下载一致生效。
- **模组页**：长按 CD 拖动、边缘自动滚动、双击启停、启停/移动历史回退；缺失前置检查。
- **工具/设置**：UI 与性能设置可折叠；启动器界面/HUD 全局与分区缩放、帧率上限/性能取舍；贴图显存排行/压缩对比（只读扫描 + BC1/BC3 估算）；PNG→DDS 转换；存档导入导出、数据迁移。
- **AI**：模组简介与合集简介 AI 翻译；合集译文可删除、否则持久保存。
- **移植层/群友反馈**：0PrepatcherAPI、SQLite 原生库、1.7.5041 ASTC 缓存修复、mipmap 警告过滤、UnityStubs `set_hideFlags` 降级空操作。
- 致谢/许可更新：RimeGua（MIT，ASTC 缓存修复移植 + 思路）、Apricityx/WorkshopAndroidDownloader（Apache-2.0，工坊内核）、Zetrith.Prepatcher（MIT）、SQLite/SQLitePCLRaw、SteamKit2（LGPL-2.1-only，C# 工坊宿主）等；详见 `CREDITS.md`、`THIRD-PARTY-NOTICES.md` 与 APK `assets/licenses/`。
- 暂停项：主题/美化包（作者要求暂时搁置）、Steam 云同步（研究记录见 `port-src/docs/STEAM-CLOUD-NOTES.md`，未实现）。

## 校验与签名

- APK 签名：沿用 0.2.x 的 `signing/port17-launcher.p12`（alias `port17`），可直接覆盖安装 0.2.2。
- SHA-256 见上。

## 已知限制

- 合集/标签仅支持公开工坊内容；不支持逐项排除标签；合集不支持自动启用/排序，已安装项也会重新下载（更新）。
- 贴图排行/压缩对比是估算值，以实际转换结果为准。
- Steam 云同步未实现；主题/美化包暂停。
- 实际账号登录、云存档、部分旧原生库 16KB 对齐等仍受设备/环境限制；请以实机测试为准。
