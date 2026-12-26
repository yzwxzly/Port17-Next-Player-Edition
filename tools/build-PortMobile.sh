#!/bin/bash
# 本机重编 PortMobile.dll（手机单机路线）
#   用法: GAME_REF=... VERSION=1.7.5028 bash build-PortMobile.sh
#   默认对着 1.7.5028 编（tools/rimref5028），输出 build-test/PortMobile.dll
#   依赖: .NET 8 SDK 的 Roslyn csc；.NET 10 运行时包 tools/dotnet-android-coreclr；
#         GAME_REF 里除 Assembly-CSharp 外是原版引用，Assembly-CSharp 必须是 fixrefs 处理过的副本
set -u
SRC=/root/workspace/port17-next/port-src
OUT=/root/workspace/port17-next/build-test
VERSION=${VERSION:-1.7.5028}
GAME_REF=${GAME_REF:-$OUT/refs5028}
R=$GAME_REF
N=/root/workspace/tools/dotnet-android-coreclr/runtimes/android-arm64/lib/net10.0
CSC=$(ls -d /usr/lib/dotnet/sdk/*/Roslyn/bincore/csc.dll 2>/dev/null | tail -1); [ -z "$CSC" ] && CSC=/usr/lib/dotnet/sdk/8.0.134/Roslyn/bincore/csc.dll
[ -z "$CSC" ] && { echo "找不到 csc.dll（需要 dotnet-sdk-8.0）"; exit 3; }
[ -f "$R/Assembly-CSharp.dll" ] || { echo "缺 $R/Assembly-CSharp.dll（用 fixrefs 生成）"; exit 3; }
mkdir -p "$OUT"
printf 'namespace PortMobile { internal static class BuiltFor { public const string Version = "%s"; } }\n' "$VERSION" > "$OUT/BuiltFor.cs"

ARGS=(-nologo -target:library -optimize+ -nullable:disable -deterministic+ -nostdlib+ -noconfig
      -langversion:latest -unsafe+ -out:"$OUT/PortMobile.dll")
for f in System.Runtime System.Runtime.Loader System.Console System.Collections System.Linq \
         System.Threading System.Threading.Thread System.Private.CoreLib System.Runtime.InteropServices \
         System.Numerics.Vectors System.Private.Xml System.Text.RegularExpressions \
         System.Reflection.Primitives System.Reflection.Emit.ILGeneration System.Reflection.Emit \
         System.Net.Http System.Private.Uri System.Net.Sockets System.Net.Primitives System.Text.Json \
         System.Collections.Concurrent System.Memory System.Text.Encodings.Web \
         System.Threading.Tasks.Parallel System.Collections.NonGeneric System.IO.Compression \
         System.Diagnostics.Process System.ComponentModel.Primitives; do
  ARGS+=("-r:$N/$f.dll")
done
for f in Assembly-CSharp UnityStubs Waylith Waylith.UnityCompat Brutal.Vulkan \
         Brutal.Vulkan.Abstractions Brutal.Vulkan.Vma Brutal.Core.Numerics System.IO.Hashing; do
  ARGS+=("-r:$R/$f.dll")
done
ARGS+=("-r:/root/workspace/tools/port17/PortHooks.dll" "-r:/root/workspace/tools/port17/0Harmony.dll")

export DOTNET_GCHeapHardLimitPercent=${DOTNET_GCHeapHardLimitPercent:-8}
rm -f "$OUT/PortMobile.dll"
for i in $(seq 1 ${BUILD_TRIES:-10}); do
  echo "[build] $VERSION 第 $i 次，$(date +%H:%M:%S)"
  dotnet "$CSC" "${ARGS[@]}" "$SRC"/mobile/*.cs "$OUT/BuiltFor.cs" 2>&1 | grep -E ': error' | sed 's#.*/mobile/##' | head -8
  if [ -f "$OUT/PortMobile.dll" ]; then
    echo "[build] 成功：$(ls -la "$OUT/PortMobile.dll" | awk '{print $5}') 字节"
    exit 0
  fi
  echo "[build] 第 $i 次失败（多半是内存被杀），等 2 秒"
  sleep 2
done
exit 1
