#!/bin/sh
# 跑全部自动化测试
set -e
cd /root/workspace/dayapp
JH=/usr/lib/jvm/java-17-openjdk-arm64
LIB=tests/lib/json-20231013.jar
rm -rf out-test
mkdir -p out-test

echo "==== 编译测试 ===="
"$JH/bin/javac" -encoding UTF-8 -cp "$LIB" -d out-test \
  src/com/local/myrili/Calc.java \
  src/com/local/myrili/Model.java \
  src/com/local/myrili/Plan.java \
  src/com/local/myrili/JsonIO.java \
  src/com/local/myrili/SnapshotPolicy.java \
  src/com/local/myrili/Tabs.java \
  src/com/local/myrili/TextParser.java \
  src/com/local/myrili/NotifyIngest.java \
  src/com/local/myrili/Duplicates.java \
  src/com/local/myrili/CountdownParser.java \
  src/com/local/myrili/TextLines.java \
  src/com/local/myrili/NotifyInbox.java \
  src/com/local/myrili/RecentWindow.java \
  src/com/local/myrili/LunarData.java \
  src/com/local/myrili/Lunar.java \
  src/com/local/myrili/Housekeeping.java \
  tests/com/local/myrili/tests/LogicTest.java \
  tests/com/local/myrili/tests/JsonTest.java \
  tests/com/local/myrili/tests/PlanTest.java \
  tests/com/local/myrili/tests/SnapshotTest.java \
  tests/com/local/myrili/tests/TabsTest.java \
  tests/com/local/myrili/tests/TextParseTest.java \
  tests/com/local/myrili/tests/NotifyIngestTest.java \
  tests/com/local/myrili/tests/DuplicatesTest.java \
  tests/com/local/myrili/tests/ScheduleListTest.java \
  tests/com/local/myrili/tests/CountdownParseTest.java \
  tests/com/local/myrili/tests/TextLinesTest.java \
  tests/com/local/myrili/tests/NotifyInboxTest.java \
  tests/com/local/myrili/tests/RecentWindowTest.java \
  tests/com/local/myrili/tests/LunarTest.java \
  tests/com/local/myrili/tests/HousekeepingTest.java

fails=0
for t in LogicTest JsonTest PlanTest SnapshotTest TabsTest TextParseTest NotifyIngestTest DuplicatesTest ScheduleListTest CountdownParseTest TextLinesTest NotifyInboxTest RecentWindowTest LunarTest HousekeepingTest; do
  echo ""
  echo "==== $t ===="
  if "$JH/bin/java" -cp "out-test:$LIB" "com.local.myrili.tests.$t"; then :; else fails=$((fails+1)); fi
done

echo ""
echo "==== APK 结构测试 ===="
if ./tests/apk_check.sh; then :; else fails=$((fails+1)); fi

echo ""
if [ "$fails" -eq 0 ]; then
  echo "全部测试通过"
else
  echo "有 $fails 组测试失败"
  exit 1
fi
