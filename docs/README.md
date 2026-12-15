# DO 网页版（iPhone 用）

安卓版的同款功能，做成 PWA：iPhone 用 Safari 打开后「添加到主屏幕」，看起来就是一个 App。

## 有什么

- 首页：今天日期 + 农历、今日安排（可打勾）、最近目标、最近倒数日
- 日程：近期安排（按时间从近到远、按天分组）、全部日程
- 倒数日：还剩 N 天 / 已经过去 N 天，支持农历与节日名
- 目标：进度条
- 一句话记日程 / 记倒数日（支持「明天七点」「每周三晚7点」「十月初四」「中秋」）
- 外观：原生 / 液态玻璃，6 种主题色
- 备份：导出/导入 JSON；导出 .ics 到苹果日历
- 数据只存在浏览器本地，不联网、不需要账号

## 提醒怎么用

打开 App 时，首页直接列出今天要做的事；需要系统闹钟的场合，用「导出到系统日历」生成 .ics，用苹果日历打开即可导入。

## 怎么装到 iPhone

### 方式 A（推荐，可离线用）
放到任意 HTTPS 静态托管上，比如 GitHub Pages / Cloudflare Pages：

1. 新建一个仓库，把本目录里的文件全部上传
2. 打开 Pages（Settings → Pages → Deploy from branch）
3. 得到类似 https://你的名字.github.io/do/ 的地址
4. iPhone Safari 打开 → 分享按钮 → 「添加到主屏幕」

### 方式 B（局域网测试）
电脑或手机起一个静态服务器，iPhone 连同一 Wi-Fi 访问。
注意：http 下不能离线缓存（Service Worker 需要 https），功能能看，离线不能。

## 本地跑测试

    node test.mjs     # 中文解析、农历换算
    node smoke.mjs    # 渲染冒烟测试

## 文件说明

    index.html     页面骨架
    style.css      样式（含液态玻璃）
    core.js        数据 / 农历 / 中文解析
    lunar.js       1901-2098 农历数据
    ui.js          渲染与交互
    sw.js          离线缓存
    manifest.json  PWA 配置
    icon-*.png     图标
