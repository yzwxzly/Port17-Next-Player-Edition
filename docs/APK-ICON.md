# APK 图标流程备忘（aapt2，aarch64 手机 proot）

我们的 base APK 原本只有 AndroidManifest / resources.arsc / lib / classes.dex / assets（无 res/）。
要给 APK 加桌面图标，用 **Termux 的 aarch64 aapt2**（官方 aapt2 只有 x86_64，手机跑不了）：

1. 从 Termux 源拿 `aapt2` 及其依赖（libfmt / zlib / libpng / libexpat / libprotobuf / abseil-cpp / libc++），解到同一前缀目录，`LD_LIBRARY_PATH=<prefix>/usr/lib <prefix>/usr/bin/aapt2 version` 能跑即可（见 /tmp/tx.py 的做法）。
2. 把二进制 manifest 用 `aapt2 dump xmltree base.apk --file AndroidManifest.xml` 导出成文本版（注意 `foregroundServiceType="dataSync"`、`launchMode="singleTask"`、`screenOrientation="sensorLandscape"/"unspecified"`、`configChanges` 用符号名、`appCategory="game"`、`gwpAsanMode="always"` 等枚举名）。
3. 图标放 `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png`（48/72/96/144/192 px），manifest `<application>` 加 `android:icon="@mipmap/ic_launcher"`。
4. `aapt2 compile --dir res -o res.zip` → `aapt2 link --manifest AndroidManifest.xml -I android.jar -o icon.apk res.zip`。
5. 合并：用 icon.apk 的 `AndroidManifest.xml` / `resources.arsc` / `res/*` 替换 base 里的对应项，**resources.arsc 必须不压缩存储**（否则安装报 -124）。
6. `align-apk.py merged.apk classes.dex aligned.apk` → `apksigner sign` → `pm install -r -d`。

注意：RimWorld 星标 + 鸭子图标含 Ludeon 商标元素，**不要提交进公开仓库**（仅玩家本地使用）。
