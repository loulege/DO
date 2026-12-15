# DO · DayOrder

**日子有序，do 也是「去做」。**

一个只跑在自己手机上的日程 / 倒数日 / 目标 App：不登录、不联网（仅检查更新时联网）、数据全部存在本机。

- 安卓端：纯 Java，无 Gradle、无 AndroidX，靠脚本直接调用 aapt2 / javac / d8 / zipalign / apksigner 构建
- 网页端（PWA）：无框架的原生 JS，可以在 iPhone 上添加到主屏幕，也可以离线使用

## 下载与在线使用

- **网页版（在线）**：<https://loulege.github.io/DO/> — iPhone 用 Safari 打开后可「添加到主屏幕」，支持离线使用
- **安卓安装包**：<https://github.com/loulege/DO/releases/latest>
- **源码**：就在本仓库，也可以点 Code → Download ZIP

安卓装好之后，以后更新直接在 App 里「设置 → 检查更新」完成。

## 更新

App 内「设置 → 检查更新」是双源并重：同时请求两个源，谁成功用谁、谁版本新用谁。

- https://do-app-2647.surge.sh/
- https://github.com/loulege/DO/releases/latest/download/

每个 GitHub Release 需要固定附件 DO-latest.apk 和 version.json（android/github-release.sh 会自动上传）。

## 功能

- **首页**：今天日期 + 农历、灵光一现（随手记想法）、今日安排、最近目标、最近倒数日
- **日程**：按天分组，支持只一次 / 每周重复、打勾完成、到点提醒
- **倒数日**：支持公历与农历、每年重复、节日名（中秋 / 腊八…）
- **目标**：进度条
- **一句话记录**：中文时间解析（明天下午三点开会 1 小时 / 每周三晚上 7 点健身 / 十月初四纪念日）
- **通知识别（仅安卓）**：读取微信 / 短信通知里的日程，待确认后再入库
- **外观**：原生 / 液态玻璃主题、6 种主题色、6 种卡片风格、自定义背景图（可拖动取景、可随翻页滚动）
- **数据**：自动快照（保留最近 10 份）、导出 / 导入备份、日历导出
- **更新**：应用内检查更新并安装；网页版设置里也能下载安卓安装包

## 目录

    android/   安卓 App 源码（Java）与构建脚本
    web/       网页版（PWA）
    docs/      产品与设计文档

## 构建安卓包

需要 JDK 17、Android SDK（platforms;android-34、build-tools;34.0.0）、zip。

    cd android
    ANDROID_SDK=$HOME/android-sdk ./build.sh
    # 产物：android/DO.apk

首次构建会自动生成签名密钥（keystore.jks，已被 .gitignore 忽略）。发布新版用：

    ./release.sh 3.3 330

## 网页版

纯静态文件，放到任意 HTTPS 静态托管即可（GitHub Pages / Cloudflare Pages / surge）。

    cd web
    python3 -m http.server 8080      # 本地预览
    node test.mjs                    # 解析与农历逻辑测试
    node smoke.mjs                   # 渲染冒烟测试

make_apkdata.py 会把 DO-latest.apk 转成 base64 的 apkdata.js，让网页能离线生成安装包（有些托管会拦截 apk 下载，所以内嵌一份更稳）。

## 测试

    cd android
    ./tests/run_all.sh

纯 Java 的核心逻辑（日期计算、中文解析、农历、JSON、去重、通知筛选等）都在桌面 JVM 上跑，约 500 项断言。

## 隐私

- 数据只存在手机本机：day.json（安卓）/ 浏览器 localStorage（网页）
- 除「检查更新」外不发起任何网络请求

## 许可证

[MIT](LICENSE)
