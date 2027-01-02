# GitHub Releases 发布清单（Port17: RimDuck）

本文件是每次公开分发 APK 前的检查清单。原则：**不发布游戏文件/游戏素材/付费模组内容**；
只发布移植层 + 启动器，玩家自备正版游戏。

## 1. 发布前必须做

- [ ] 在仓库根目录确认 LICENSE / THIRD-PARTY 与 `host/licenses/` 同步；新增依赖时补许可文件。
- [ ] 更新 `host/AndroidManifest.xml` 的 `android:versionCode`（每版 +1）和 `android:versionName`，重新编译底包。
- [ ] 编译新的 `PortMobile.dll` / `PortHooks.dll` / `PortWindowing.dll`（对应支持的 1.7 构建），更新 payload。
- [ ] `version.txt` / `payload.txt` 标记与移植层版本一致。
- [ ] 实测：安装覆盖、启动器启动、模组页、工坊页、导入模组、更新移植层 DLL、1.7.5005 与 1.7.5041（若可）。
- [ ] 检查 APK 内**没有**游戏本体/DLC 文件、`Assembly-CSharp.dll` 等游戏程序集、付费模组内容。
- [ ] 生成 `sha256sum Port17-RimDuck.apk` 并写入 Release 说明。
- [ ] 用同一签名密钥（`signing/port17-launcher.p12`）；**密钥、密码、`.gh-token` 绝不提交仓库**。
- [ ] Release 资产只放 APK（可选：`*.sha256`），不要塞进源码树历史。

## 2. Release 说明模板

```
Port17: RimDuck <versionName> (versionCode <n>)

⚠️ 本 APK 不含 RimWorld 游戏本体、DLC、游戏素材或任何付费模组。
请使用你自己合法拥有的游戏文件（1.7 系列）在启动器里「重新导入游戏」。
与 Ludeon Studios / Valve 无任何关联。

变更：
- ...
- ...

校验：
- SHA-256: <sha256>
- 签名证书 SHA-256: <apksigner verify --print-certs 输出>

已知限制：
- ...
```

## 3. GitHub 二次验证（2FA）

GitHub 对写权限/发布操作的账户要求启用 2FA：

1. GitHub → Settings → Password and authentication → **Enable two-factor authentication**。
2. 推荐 **Authenticator app（TOTP）**：Aegis / Microsoft Authenticator / Google Authenticator /
   1Password 等；设置页二维码在自己手机上看不到时点 **setup key**，复制密钥手动填入。
3. 输入 6 位验证码启用。
4. 立即保存 **Recovery codes**（离线保存；不要只截图在同一个手机里）。
5. 可再加 **Passkey**（手机指纹登录）；浏览器登录才需要 2FA 码，命令行 PAT 推送照常使用。
6. 检查 PAT：Settings → Developer settings → Personal access tokens，权限只给所需仓库/contents，
   设置合理过期时间；用完及时轮换。不要把 PAT 写进仓库或日志。

## 4. 发布命令（本机示例）

```
# 计算校验值
sha256sum dist/Port17-RimDuck.apk

# 创建 GitHub Release（示例，需要 gh 或网页操作）
gh release create v<version> dist/Port17-RimDuck.apk \
  --title "Port17: RimDuck <version>" --notes-file RELEASE_NOTES.md
```

## 5. 法律与声明

- RimWorld / 相关 DLC 为 Ludeon Studios 的版权/商标作品；Steam / Steam 创意工坊为 Valve 的服务/商标。
- 本项目与 Ludeon、Valve 无关联、未获授权；不要使用 RimWorld 官方 Logo 或素材作为应用图标/启动画面。
- 不提供游戏本体下载；不内置第三方模组文件（群友整合包另行获取并遵守各模组许可）。
- 第三方组件的许可与版权声明见 `host/licenses/`（APK 内 `assets/licenses/`）与 About 页。
