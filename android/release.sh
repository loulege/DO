#!/bin/sh
# 出包：构建 -> 归档旧版安装包 -> 更新网页版里的安装包与版本信息
# 用法：./release.sh 3.2 320
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)
VN=${1:-}
VC=${2:-}
DEST=${DEST:-"$ROOT/dist-out"}
ARCHIVE="$DEST/历史版本"
WEB=${WEB:-"$ROOT/../web"}

cd "$ROOT"
mkdir -p "$ARCHIVE" "$DEST"

if [ -n "$VN" ]; then
  VC=${VC:-1}
  VC="$VC" VN="$VN" ./build.sh
else
  ./build.sh
fi

NAME=${VN:-latest}
for f in "$DEST"/DO-v*.apk; do
  [ -e "$f" ] || continue
  base=$(basename "$f")
  [ "$base" = "DO-v$NAME.apk" ] && continue
  if [ -e "$ARCHIVE/$base" ]; then rm -f "$f"; else mv "$f" "$ARCHIVE/$base"; fi
done

mkdir -p "$ROOT/dist"
cp "$ROOT/DO.apk" "$ROOT/dist/DO-v$NAME.apk"
cp "$ROOT/DO.apk" "$DEST/DO-v$NAME.apk"

if [ -d "$WEB" ]; then
  cp "$ROOT/DO.apk" "$WEB/DO-latest.apk"
  if [ -f "$WEB/make_apkdata.py" ]; then
    (cd "$WEB" && python3 make_apkdata.py) || true
  fi
  printf '{"versionName":"%s","versionCode":%s}' "$NAME" "$VC" > "$WEB/version.json"
  echo "已同步到网页版：$WEB"
fi

echo "当前版本：$DEST/DO-v$NAME.apk"
