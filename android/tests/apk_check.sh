#!/bin/sh
# 结构测试：检查打出来的 APK 是否真的具备 PRD 要求的能力
set -e
cd /root/workspace/dayapp
APK="我的日子.apk"
BT=/root/android-sdk/build-tools/34.0.0
AAPT2=/root/workspace/android-build/bin/aapt2
fail=0

ok() { echo "  ✓ $1"; }
bad() { echo "  ✗ $1"; fail=1; }

echo "== 签名 =="
if "$BT/apksigner" verify "$APK" >/dev/null 2>&1; then ok "签名有效"; else bad "签名无效"; fi

echo "== 基本信息 =="
BADGING=$("$AAPT2" dump badging "$APK")
echo "$BADGING" | grep -q "package: name='com.local.myrili'" && ok "包名 com.local.myrili" || bad "包名不对"
echo "$BADGING" | grep -q "launchable-activity: name='com.local.myrili.MainActivity'" && ok "有桌面入口 MainActivity" || bad "缺少桌面入口"
echo "$BADGING" | grep -q "application-label:'DO'" && ok "应用名 DO" || bad "应用名不对"
echo "$BADGING" | grep -q "sdkVersion:'26'" && ok "最低支持 Android 8.0 (API 26)" || bad "minSdk 不对"
echo "$BADGING" | grep -q "targetSdkVersion:'34'" && ok "目标 API 34" || bad "targetSdk 不对"

echo "== 权限 =="
PERMS=$("$AAPT2" dump permissions "$APK")
for p in POST_NOTIFICATIONS SCHEDULE_EXACT_ALARM USE_EXACT_ALARM RECEIVE_BOOT_COMPLETED; do
  echo "$PERMS" | grep -q "$p" && ok "声明权限 $p" || bad "缺少权限 $p"
done

echo "== 组件 =="
XTREE=$("$AAPT2" dump xmltree --file AndroidManifest.xml "$APK")
for c in MainActivity NotifyReceiver DailyReceiver BootReceiver NotifyListener ConfirmReceiver WatchdogReceiver; do
  echo "$XTREE" | grep -q "$c" && ok "注册组件 $c" || bad "缺少组件 $c"
done
echo "$XTREE" | grep -q "BOOT_COMPLETED" && ok "开机后能重排提醒" || bad "缺少 BOOT_COMPLETED"
echo "$XTREE" | grep -q "BIND_NOTIFICATION_LISTENER_SERVICE" && ok "通知监听服务已加权限声明" || bad "通知监听服务缺少权限声明"
echo "$XTREE" | grep -q "android.service.notification.NotificationListenerService" && ok "通知监听服务有正确 intent-filter" || bad "通知监听服务 intent-filter 不对"

echo "== 包内文件 =="
LIST=$(unzip -l "$APK")
echo "$LIST" | grep -q "classes.dex" && ok "含 classes.dex" || bad "缺少 dex"
echo "$LIST" | grep -q "resources.arsc" && ok "含 resources.arsc" || bad "缺少资源表"
echo "$LIST" | grep -q "res/drawable" && ok "含图标资源" || bad "缺少资源"

echo "== 代码类 =="
for cls in MainActivity Pages Dialogs Store Model Calc Alarms Ui SwipeFrame Tabs TextParser \
           NotifyListener NotifyConfig NotifyIngest SnapshotPolicy JsonIO Plan Duplicates \
           CountdownParser NotifyLog Pending ConfirmReceiver TextLines WatchdogReceiver NotifyInbox RecentWindow; do
  if unzip -p "$APK" classes.dex | tr -d '\0' | grep -q "$cls"; then ok "dex 含 $cls"; else bad "dex 缺少 $cls"; fi
done

echo ""
if [ "$fail" -eq 0 ]; then echo "结构测试全部通过"; else echo "结构测试有失败项"; exit 1; fi
