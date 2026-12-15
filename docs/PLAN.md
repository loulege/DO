# 「我的日子」开发计划 v1

依据：`PRD.md` v1.0 · 日期：2026-12-12 · 目标产物：一个可直接安装的 APK

---

## 0. 总览

| 里程碑 | 内容 | 产出 | 预计工时 | 状态 |
|---|---|---|---|---|
| M1 | 构建环境 + 空壳 APK 打通 | 能装能开的空 App | 0.5h | **环境已就绪**，待出包 |
| M2 | 工程骨架：Manifest、主题、底部导航 | 三个空标签页 | 0.5h | 未开始 |
| M3 | 数据层：日期逻辑 + 本地存储 | 单测全绿 | 1h | 草稿已写 |
| M4 | 四个界面 + 编辑弹窗 | 可增删改查 | 2.5h | 草稿已写一半 |
| M5 | 到点提醒（含关 App/重启机） | 通知能响 | 1h | 草稿已写 |
| M6 | 自动备份 + 导出 / 导入 | 数据可救回 | 0.5h | 未开始 |
| M7 | 打包、自测、交付 | APK + 安装说明 | 0.5h | 未开始 |

**原则**：每个里程碑结束都能装到手机上验一次，不攒到最后一次性调试。

**技术路线（已定）**：不走 Gradle。手机可用内存只有 2.6G，Gradle + AGP 要再下 300MB 依赖且容易 OOM；改用 aapt2 → javac → d8 → zipalign → apksigner 五步手工构建，脚本化，秒级出包。

---

## 1. M1 构建环境与空壳打通（关键风险前置）

**已完成**
- JDK 17（arm64：`/usr/lib/jvm/java-17-openjdk-arm64`），javac 可用
- Android SDK：`/root/android-sdk`，含 platforms/android-34、build-tools/34.0.0、platform-tools（约 350MB）
- 踩过的坑：JAVA_HOME 不能写 `-amd64` 路径，这台是 arm64

**要做**
1. 建工程目录：

```
/root/workspace/dayapp/
├── AndroidManifest.xml
├── build.sh                 # 一键出包
├── keystore.jks             # 自签证书（一次性生成）
├── res/drawable/ic_app.xml  # 图标
├── res/drawable/ic_small.xml# 通知小图标
└── src/com/local/myrili/*.java
```

2. 生成签名（有效期 30 年，口令写死在本地脚本即可）：

```sh
keytool -genkeypair -keystore keystore.jks -alias myrili \
  -keyalg RSA -keysize 2048 -validity 10950 \
  -storepass dayapp123 -keypass dayapp123 -dname "CN=MyRili"
```

3. `build.sh` 五步（后续所有验证都靠它）：

```sh
SDK=/root/android-sdk; BT=$SDK/build-tools/34.0.0
JAR=$SDK/platforms/android-34/android.jar
JH=/usr/lib/jvm/java-17-openjdk-arm64

$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $JAR --manifest AndroidManifest.xml \
  -R out/res.zip --java out/gen --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 1 --version-name 1.0
$JH/bin/javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $JAR \
  -d out/classes @out/sources.txt
$BT/d8 --lib $JAR --min-api 26 --output out/dex @out/classlist.txt
cp out/base.apk out/app.apk && (cd out/dex && zip -q -j ../app.apk classes.dex)
$BT/zipalign -f 4 out/app.apk out/app-aligned.apk
$BT/apksigner sign --ks keystore.jks --ks-pass pass:dayapp123 \
  --key-pass pass:dayapp123 --out myrili.apk out/app-aligned.apk
```

（`zip` 若缺失先 `apt-get install -y zip`）

**M1 出口条件**：空壳 APK 装进手机能启动、能显示一行字 → 证明整条构建链路通了，后面所有工作都有落点。

---

## 2. M2 工程骨架

1. `AndroidManifest.xml`：
   - 包名 `com.local.myrili`，minSdk 26 / targetSdk 34
   - 权限：`POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`USE_EXACT_ALARM`、`RECEIVE_BOOT_COMPLETED`
   - 注册：MainActivity（launcher）、NotifyReceiver、DailyReceiver、BootReceiver（BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED）
   - 主题 `@android:style/Theme.Material.Light.NoActionBar`，图标 `@drawable/ic_app`
2. `MainActivity` 外壳：顶栏（标题 + ＋ + ⋯）、内容区、底部三标签
3. 状态栏浅色底 + 深色字，导航栏同底色

**出口条件**：能切换三个空标签，标题跟着变，返回键行为正常。

---

## 3. M3 数据层

**已写草稿**：`Calc.java`（纯日期逻辑）、`Store.java`（JSON 落盘 + 自动备份 + 导入导出）

**要做**
1. 补齐 `Store`：损坏文件改名留档、导入前留 `before-import.json`
2. 写 `tests/LogicTest.java`（普通 JVM main，不依赖 Android），覆盖：
   - 一次性日程只在指定日期命中
   - 每周三日程：本周三、下周三都命中，周四不命中
   - 每年重复：今年已过 → 算到明年；2 月 29 日在平年按 28 日
   - 倒数天数：30 天后 = 30、当天 = 0、昨天 = −1
   - 跨年：12 月 31 日建"每年 1 月 1 日"→ 剩 1 天
3. `sh test.sh` 用桌面 javac 直接跑

**出口条件**：`LogicTest` 全绿；把测试值手工记进 PRD 验收表对应行。

---

## 4. M4 界面与交互

**已写草稿**：`Ui.java`（样式工具）、`Pages.java`（首页/日程/倒数日/目标四个页面）

**要做**
1. `Dialogs.java`：三个编辑弹窗
   - 日程：标题、只这一次/每周重复切换、日期选择或星期多选、开始/结束时间、是否提醒、删除
   - 倒数日：标题、日期、每年重复
   - 目标：标题、目标值、当前值、单位、删除
   - 统一规则：标题为空不让保存；保存后立即落盘 + 重排提醒 + 刷新当前页
2. `MainActivity` 接线：＋ 的分页行为、⋯ 菜单（导出/导入/关于）、页面重建、状态保持
3. 补齐首页/日程/倒数日/目标的空状态与点击反馈

**出口条件**：能新建、编辑、删除三类数据，首页与各页同步刷新。

---

## 5. M5 提醒

**已写草稿**：`Alarms.java`、`NotifyReceiver`、`DailyReceiver`、`BootReceiver`

**要做**
1. 首次启动申请通知权限（Android 13+）
2. Android 12+ 检测精确闹钟权限，没有就弹一次「去设置允许」的引导
3. 每次数据变化 / 开 App / 每日 0:10 / 重启手机 → 重排未来 8 天提醒
4. 通知点击进 App；删日程或已打勾的当天不再响

**出口条件**：见验收 A7–A10，特别是「清后台仍响」「重启后仍响」。

---

## 6. M6 备份与恢复

1. 导出：系统「保存文件」界面，默认名 `我的日子-备份-年-月-日.json`
2. 导入：选文件 → 校验结构 → 弹「会覆盖现有数据」→ 覆盖 + 立即刷新
3. 自动备份目录维护（保留 7 份）

**出口条件**：A17、A18。

---

## 7. M7 打包与交付

1. versionCode/versionName 定为 1 / 1.0
2. 产物复制到 `/sdcard/Download/DSH-Go/我的日子-v1.apk`
3. 写 `安装说明.md`：允许未知来源、首次打开要给的三个权限、卸载会丢数据
4. 逐条跑 A1–A20，结果记进 `验收记录.md`

---

## 8. 验收映射（PRD A1–A20 → 里程碑）

| 验收 | 在哪一步完成 |
|---|---|
| A1 安装可开、离线 | M1 / M7 |
| A2 日期头 | M4 |
| A3–A6 日程增删改、打勾、重复 | M4 |
| A7–A10 通知与失效 | M5 |
| A11–A14 倒数日 | M3 + M4 |
| A15 目标同步 | M4 |
| A16 数据不丢 | M3 |
| A17–A18 备份恢复 | M6 |
| A19 空状态 | M4 |
| A20 布局与中文 | M4 / M7 |

---

## 9. 风险与应对

| 风险 | 概率 | 应对 |
|---|---|---|
| 手工构建参数踩坑（aapt2/javac 版本） | 中 | M1 先用空壳跑通，问题在最便宜的时候暴露 |
| 手机内存不足导致 javac/d8 被杀 | 低 | 限 `-Xmx512m`，不用 Gradle |
| 国产系统杀后台，通知不响 | 中 | 用 `setExactAndAllowWhileIdle`；说明里教用户关电池优化、允许自启动；这是系统限制，App 只能尽量 |
| 精确闹钟权限被拒 | 中 | 首次使用弹引导，拒绝则退化为近似提醒（仍会响，可能差几分钟） |
| 安装被拦（未知来源） | 低 | 安装说明里写清步骤 |
| 卸载丢数据 | 确定会发生 | 明确写进说明，引导导出备份 |
| 无法自动 UI 测试 | — | 纯逻辑用桌面单测，界面靠 A1–A20 手工验 |

---

## 10. 文件清单与现状

| 文件 | 作用 | 状态 |
|---|---|---|
| Calc.java | 日期计算 | 草稿 |
| Store.java | 数据模型 + 落盘 + 备份 | 草稿 |
| Ui.java | 样式工具 | 草稿 |
| Alarms.java / 三个 Receiver | 提醒 | 草稿 |
| Pages.java | 四个页面 | 草稿 |
| Dialogs.java | 编辑弹窗 | **待写** |
| MainActivity.java | 外壳与接线 | **待写** |
| AndroidManifest.xml / build.sh / 图标 | 打包 | **待写** |
| tests/LogicTest.java | 日期逻辑单测 | **待写** |

> 说明：草稿是上一轮按口头需求先起的底层文件，尚未编译验证；PRD 定稿后按本计划逐条对，不对就以 PRD 为准改。

---

## 11. 下一步（等你说开始）

1. 跑 M1：生成签名 + build.sh + 空壳 APK，装到手机确认能开
2. 打通后按 M2 → M7 顺序推进，每步做完汇报一次，你手机上验一次
