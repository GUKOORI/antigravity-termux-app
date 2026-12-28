<div align="center">

<img src="app/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="Antigravity Termux App Icon" />

# Antigravity Termux App

**给手机 Termux 版 `agy --hub` 做的 52.6 KB 全屏 WebView 套壳：桌面点开自动起服务、自动抓 Token，未登录自动转浏览器完成 Google 认证。**

[![Release](https://img.shields.io/github/v/release/GUKOORI/antigravity-termux-app?style=flat-square&color=2563EB)](https://github.com/GUKOORI/antigravity-termux-app/releases/latest)
[![Bilibili Demo](https://img.shields.io/badge/Bilibili-%E6%BC%94%E7%A4%BA%E8%A7%86%E9%A2%91-FB7299?style=flat-square&logo=bilibili&logoColor=white)](https://www.bilibili.com/video/BV1u82wzsEw1/)
[![Build APK](https://github.com/GUKOORI/antigravity-termux-app/actions/workflows/build.yml/badge.svg)](https://github.com/GUKOORI/antigravity-termux-app/actions/workflows/build.yml)
[![APK Size](https://img.shields.io/badge/APK-52.6%20KB-059669?style=flat-square)](https://github.com/GUKOORI/antigravity-termux-app/releases/latest)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(%E6%97%A0%E9%9C%80Root)-3DDC84?style=flat-square)](#)
[![License](https://img.shields.io/github/license/GUKOORI/antigravity-termux-app?style=flat-square)](LICENSE)

🎬 **[点击观看 B 站实机演示视频（85 秒一镜到底）](https://www.bilibili.com/video/BV1u82wzsEw1/)**

</div>

---

## 🤔 这是什么？

Google Antigravity CLI（`agy`）原生提供了 Android ARM64 构建，在手机 Termux 里不用虚拟机就能直接跑，而且自带一个 **`agy --hub`** 模式——会在本机 `localhost:4400` 起一套完整的图形化 Web 界面（同时支持读写手机本地存储和跑 Termux 终端命令）。

直接用浏览器打开它虽然也能用，但日常有 3 个小麻烦：
1. 每次都得先切进 Termux 手敲 `agy --hub`；
2. 必须复制终端打印的 `http://localhost:4400/#t=<token>` 链接再切浏览器粘贴认证；
3. 手机浏览器顶部一直占着一条网址栏。

**说白了，本项目就是一个专门给 `agy --hub` 用的极简全屏 WebView 套壳（无第三方库，仅 52.6 KB），只干 4 件实打实的事：**
- **免终端折腾 Google 登录**：检测到 `agy` 未登录时，自动拉起 `agy login` 并把 OAuth 链接直接转到 Chrome 轻窗口打开（不用在 Termux 小屏里手动选字复制 400 字符链接）；授权后看到 `Sign-in complete` 直接关掉网页即可自动等待令牌落盘并进入全屏。若走 `--no-browser` 返回验证码，也可直接在 App 的**安卓原生输入框**粘贴提交，避开 Termux TUI 粘贴失灵的坑。
- **自动拉起**：桌面点一下图标，检测到 4400 端口没开就自动在 Termux 后台执行 `agy --hub`。
- **自动填 Token**：通过 Termux 官方 `RUN_COMMAND` + 私有 `PendingIntent` 自动接回 `#t=<token>` 并写入持久化 Cookie，省去每次手动复制粘贴。
- **纯黑无顶栏全屏**：干掉浏览器地址栏，支持文件/图片上传、返回键历史和双击防误触退出。

> **适合谁？** 已经（或打算）在安卓 Termux 里用 `agy --hub` 读写手机本地文件/跑本地命令，但嫌每次开终端、贴 Token、看浏览器顶栏麻烦的玩家。另外，本项目也可以直接在手机 Termux 里用底层命令 **4 秒本地自编译出 APK**，不依赖电脑和 Android Studio。

---

## 🚀 2 步上手

> 前提：手机已安装 [Termux](https://f-droid.org/packages/com.termux/)（推荐从 F-Droid 或 GitHub Releases 安装）。

### 第 1 步：在 Termux 里装好 `agy` 并允许外部调用（仅需执行一次）

```bash
# 1. 安装官方原生 android_arm64 版 agy CLI
curl -fsSL https://antigravity.google/cli/install.sh | bash

# 2. 允许 App 在后台调用 Termux 启动 agy --hub 并取回 Token
mkdir -p ~/.termux
grep -q '^allow-external-apps *= *true' ~/.termux/termux.properties 2>/dev/null \
  || echo 'allow-external-apps = true' >> ~/.termux/termux.properties
termux-reload-settings
```

<details>
<summary>📌 可选：给 Termux 打通手机共享存储（方便读写 Download / 相册 / 微信保存的文件）</summary>

```bash
termux-setup-storage
mkdir -p ~/storage/downloads/agy_work
ln -s ~/storage/downloads/agy_work ~/work
```
> 建议在手机系统设置里将 **Termux 省电策略设为「无限制 / 允许后台运行」**（无需长期开启通知栏的 `Acquire wakelock` 唤醒锁，空闲待机几乎不耗电）。

</details>

### 第 2 步：安装 APK，点开即用

1. 前往 **[GitHub Releases](https://github.com/GUKOORI/antigravity-termux-app/releases/latest)** 下载最新 APK（`Antigravity-v3.3.apk`）并安装。
2. 桌面点开 **Antigravity** 图标，首次弹窗点击 **允许「在 Termux 环境中运行命令」**。
3. 若尚未登录 Google 账号，App 会自动弹出 Chrome 轻窗口让你点账号授权（如网页给出验证码，直接切回 App 的原生输入框粘贴提交即可）；登录完成后自动拉起 `agy --hub` 并抓取 Token 秒进全屏！

---

## 🛠️ 进阶：在手机 Termux 里 4 秒自编译 APK

不想装预编译包，或者想自己改代码/图标，直接在手机 Termux 里就能编（无需电脑和 Android Studio）：

```bash
# 安装 Termux 原生 ARM64 编译工具链
apt-get update -y
apt-get install -y aapt aapt2 d8 apksigner openjdk-21

# 克隆并一键编译、对齐、签名、校验（首次会自动下载 API 34 android.jar）
git clone https://github.com/GUKOORI/antigravity-termux-app.git
cd antigravity-termux-app
./scripts/build.sh
```
约 4 秒后在当前目录生成签名好的 `Antigravity.apk`（约 52 KB）。

> **升级提示**：如果之前装过 CI 签名的 Release 包而改为本机自编译（或反之），因签名证书不同，先卸载旧版再安装即可。

---

<details>
<summary>📁 项目结构与踩坑记录（开发者可展开查看）</summary>

### 目录结构
```text
antigravity-termux-app/
├── app/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── mipmap-xxxhdpi/ic_launcher.png   # 纯 Python 生成的 192×192 星轨图标
│   │   ├── values/styles.xml
│   │   └── xml/network_security_config.xml  # 仅放行 localhost / 127.0.0.1 明文 HTTP
│   └── src/com/local/antigravity/
│       ├── MainActivity.java                # 全屏 WebView + 自动拉起与 Token 登录
│       └── TermuxResultReceiver.java        # 私有 PendingIntent 回调接收 Termux stdout
├── scripts/
│   ├── build.sh                             # Termux 一键本地编译、对齐、签名、校验脚本
│   ├── generate_icon.py                     # 67 行纯 Python 标准库图标生成器
│   └── start-agy-hub.sh                     # 独立终端启动脚本（v3.0 App 已内置，无需手动拷贝）
└── .github/workflows/build.yml              # GitHub Actions 自动编译校验流水线
```

### 踩坑与实现细节
1. **Token 内存直传不落盘**：v3.0 通过 Termux 官方 `com.termux.RUN_COMMAND_PENDING_INTENT` 配合显式私有广播接收器（`android:exported="false"`）直接在内存中接收 stdout，Token 不会写入 `/sdcard`，也不受 Android 10–16 后台启动 Activity 限制。
2. **为什么编译临时目录要放 `$HOME/.cache`？**：Android 共享存储（`/sdcard/Download`）在 FUSE 层遍历时可能返回重复条目，直接在其下编译会导致 `d8` 报 `defined multiple times`。把中间目录放进 Termux 内部存储并用 `sort -u` 去重即可彻底规避。
3. **为什么要先切 `about:blank` 再加载 `#t=...`？**：WebView 停留在 `http://localhost:4400/` 时，直接 `loadUrl("http://localhost:4400/#t=...")` 会被视为同页锚点跳转而不重新加载 `main.js`，先切空白页延迟 120ms 再跳转可强制完整重载并持久化 CSRF Cookie。
4. **微信 / QQ 文件读取**：Android 11+ 沙盒锁死 `Android/data/`，在微信/QQ 里点一下 **「保存到手机」**（存入 `Download/WeiXin/` 或 `Download/QQ/`）即可被本地 Agent 读取。

</details>

---

## 📄 开源协议

本项目基于 [MIT License](LICENSE) 开源，欢迎提 Issue 或 PR 一起完善。
