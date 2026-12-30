# 启动器内（游戏外）Steam 创意工坊：构建说明（2026-12-30 实验）

目标：把 [Apricityx/WorkshopAndroidDownloader](https://github.com/Apricityx/WorkshopAndroidDownloader) 的
`steam-protocol` + `workshop-core`（Kotlin/JVM）编进启动器的 classes.dex，让启动器自己搜索/查看/下载工坊模组。

## 已经跑通的步骤（本机 /tmp 下）
1. 下载 `steam-protocol/src/main/**`、`workshop-core/src/main/**` 源码（25 个文件，314KB）。
2. 依赖（Maven Central）：protobuf-javalite 4.29.1、okhttp-jvm 5.3.2、okio-jvm 3.9.1、kotlinx-coroutines-core-jvm 1.8.1、
   kotlinx-serialization-json/core-jvm 1.7.3、xz 1.10、kotlin-stdlib 2.2.21；编译工具 kotlin-compiler-embeddable 2.2.21 + kotlin-reflect + annotations + protoc 29.1（linux-aarch_64）。
3. `protoc -I steam-protocol/src/main/proto --java_out=lite:gen steam_messages.proto content_manifest.proto` → 82 个 Java 文件 → javac。
4. `K2JVMCompiler -no-stdlib -jvm-target 17 -classpath <gencls+依赖> -d kcls <所有 .kt + adapter/port17/workshop/Bridge.kt>`。
   - 注意：`WorkshopChunkProcessor.kt` 里的 `decompressVzstd` 依赖 zstd-jni 原生库（glibc 版，Android 用不了）→
     已改成抛错（"VZstd chunk: zstd is not available in this build"）；VZip（LZMA，xz jar 纯 Java）仍可用。
5. 把 kcls + gencls 打成 jar，和启动器的 classes（jct）一起 `d8 --release --min-api 26 --lib android.jar` + 依赖 jar →
   得到**单个 classes.dex，约 6.9MB**（合并后仍 <64K 方法，无需多 dex）。
6. align-apk.py（base workbench APK）+ 这个 dex → apksigner → pm install。

## adapter（port17/workshop/Bridge.kt）
- `search(appId, query, page)`：抓 `steamcommunity.com/workshop/browse` 的 HTML（`workshopItem` 块里的
  `data-publishedfileid` 与 `workshopItemTitle`）。
- `details(appId, id)`：`PublishedFileResolver.resolve`（ISteamRemoteStorage/GetPublishedFileDetails，无需 key）→ metadataJson。
- `download(appId, id, outDir, WsCallback)`：`WorkshopDownloadEngine`（Direct file_url / UGC manifest+chunk，匿名 CM），
  进度回调 `onState/onProgress/onLog/onDone`。
- 启动器 Java：模组页 →「Steam 创意工坊（游戏外）：搜索 / 下载 / 更新」→ 对话框（搜索 / 查看 / 下载）→ 下载到
  `game/.wsdl/<id>` → 完成后移动到 `game/Mods/<id>`（游戏启动时 StartupHook 会自动处理模组程序集）。

## 已知问题 / 网络限制（本机实测 2026-12-30）
- `api.steampowered.com` 通（GetPublishedFileDetails 可用）。
- **`steamcommunity.com` 在本机网络连接超时** → HTML 搜索会失败；`IPublishedFileService/QueryFiles` 无 key 返回 403。
  → 关键词搜索需要 Steam Web API key（https://steamcommunity.com/dev/apikey，需在能访问社区的网络里申请），或改用 ID/链接。
- Steam CM（WebSocket）下载在手机上是否可达 **尚未实测**（要真点一次下载才知道）。

## 许可
WorkshopAndroidDownloader 为独立开源项目（见其仓库 LICENSE）；本项目只编译使用其 :steam-protocol / :workshop-core 作参考/依赖，发布前按它的许可以及在 CREDITS 中注明。

## 坑（2026-12-31 修复）
- **okio 版本**：okhttp 5.3.2 依赖 okio-jvm **3.16.4**（我们一开始用 3.9.1，运行时 NoSuchMethodError: Okio.socket）。用 3.16.4。
- **别漏 DOTNET_DEX**：原有 mk 脚本的 d8 输入除了 launcher classes 还有 `libSystem.Security.Cryptography.Native.Android.dex`
  （提供 net.dot.android.crypto.DotnetProxyTrustManager 等）。自定义 d8 合并时漏了它 → 进游戏时
  libSystem.Security.Cryptography.Native 找不到 Java 类直接 SIGABRT（"GetClassGRef: class net/dot/android/crypto/DotnetProxyTrustManager was not found"）。
  → d8 输入必须带上 `/root/workspace/tools/dotnet-android-coreclr/runtimes/android-arm64/native/libSystem.Security.Cryptography.Native.Android.dex`。
- apksigner 被杀时可能留下不完整的输出文件：判断签名成功要看退出码 + zipfile.testzip()，不能只看文件存在。

## 再记两个坑（2026-12-31 修）
- **kotlinx-serialization 编译器插件必须加**：`K2JVMCompiler ... -Xplugin=kotlin-serialization-compiler-plugin-embeddable-2.2.21.jar`，
  否则运行时报 "Serializer for class 'GetPublishedFileDetailsEnvelope' is not found"（@Serializable 的 $$serializer 不会生成）。
- 搜索结果页的 HTML 已改成内嵌 JSON（`\"publishedfileid\":\"<id>\"` + 后面约 200 字节的 `\"title\":\"…\"`）；
  Bridge.parseSearch 用这个格式匹配（旧的 `data-publishedfileid` / `workshopItem` 已无）。
- 适配层源码：`tools/workshop-adapter/Bridge.kt`（编译时放到 kotlin 源里一起编）。

## zstd（VZstd chunk）2026-12-31
- zstd-jni 的原生库是 glibc 的，Android 用不了 → 换成 **io.airlift:aircompressor 2.0.3**（纯 Java Zstandard 解压，255KB）。
  WorkshopChunkProcessor.decompressVzstd 改为 io.airlift.compress.zstd.ZstdDecompressor().decompress(...)；d8 输入加 aircompressor.jar。

## zstd 最终方案（2026-12-31）
- 参考项目 Android 端用的是 `com.github.luben:zstd-jni:1.5.6-9@aar`（AAR 里带 `jni/arm64-v8a/libzstd-jni-1.5.6-9.so`）。
- aircompressor 纯 Java 版**不行**：它用 `sun.misc.Unsafe.ARRAY_BYTE_BASE_OFFSET`，Android libcore 没有该字段（NoSuchFieldError）。
- 做法：从 AAR 取 `classes.jar`（进 d8 输入）和 `jni/arm64-v8a/libzstd-jni-1.5.6-9.so`（加进 APK 的 `lib/arm64-v8a/`，STORED；align-apk.py 会 4096 对齐）；
  `WorkshopChunkProcessor.decompressVzstd` 改回调用 `com.github.luben.zstd.Zstd.decompress`。
- workbench base APK 已更新为带该 .so 的版本（entries 80）。

## 工坊模组更新（2026-12-31 晚）
- 模组页顶部：一行两个小按钮「创意工坊…」「检查工坊更新」（原来的两行金色文字已去掉，省空间）。
- Bridge.detailsBatch(appId, ids)：批量 GetPublishedFileDetails，Java 里逐行解析 id/title/time_updated/file_size/hcontent。
- 更新检查：工坊来源的已装模组（文件夹名为纯数字）→ detailsBatch → 与 `game/.wsinfo/<id>.txt` 里的 time_updated 比较；
  第一次只登记基线；有变化 → 弹「工坊模组更新（N）」→「全部更新」→ ProgressDialog 依次 Bridge.download → 替换 Mods/<id> → 写回 .wsinfo。
