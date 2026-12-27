<div align="center">

<img src="app/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="Antigravity Termux App Icon" />

# Antigravity Termux App

**把完整桌面级 Google Antigravity 装进安卓手机，装上就能直接操作手机本地文件 + 云端项目！**

[![Release](https://img.shields.io/github/v/release/GUKOORI/antigravity-termux-app?style=flat-square&color=2563EB)](https://github.com/GUKOORI/antigravity-termux-app/releases/latest)
[![Build APK](https://github.com/GUKOORI/antigravity-termux-app/actions/workflows/build.yml/badge.svg)](https://github.com/GUKOORI/antigravity-termux-app/actions/workflows/build.yml)
[![APK Size](https://img.shields.io/badge/APK-48.5%20KB-059669?style=flat-square)](https://github.com/GUKOORI/antigravity-termux-app/releases/latest)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(%E6%97%A0%E9%9C%80Root)-3DDC84?style=flat-square)](#)
[![License](https://img.shields.io/github/license/GUKOORI/antigravity-termux-app?style=flat-square)](LICENSE)

</div>

---

## 🤔 这是什么？有什么用？

Google Antigravity CLI（`agy`）其实原生支持 Android ARM64（Termux 直接运行，**无需 Root、无需虚拟机**），并且自带一个隐藏的宝藏模式 **`agy --hub`** —— 启动后会在本机提供一套**和桌面端几乎一模一样的图形化 Web 界面**（支持传图、切模型、预览文件、Markdown 渲染、调用本地工具）。

但直接在手机上用它有 3 个痛点：
1. 每次都得先切进 Termux 手敲 `agy --hub`；
2. 必须手动复制终端里的 `http://localhost:4400/#t=<token>` 链接去浏览器粘贴认证；
3. 浏览器里顶着一条丑丑的网址栏，体验割裂。

**本项目就是解决这 3 个痛点的「傻瓜化全屏套壳 App」（仅 48.5 KB）：**
- **桌面点一下图标，全自动搞定**：后台静默拉起 `agy --hub` → 自动从 Termux 内存直传抓取认证 Token → 自动写入 Cookie → **3 秒直接进入纯黑无地址栏全屏界面**！
- **手机里就能拥有完整本地 Agent**：不再局限于云端网页，它可以直接跑在你手机本机上！

### 🌟 装完之后你能用手机干什么？
- **本地 + 云端全打通**：随时看云端项目的同时，直接读写手机 `/sdcard/Download`、相册、微信/QQ 保存到本地的文档和图片。
- **把 AI 当手机本地管家**：一句话扫描清理下载目录陈年安装包与大文件、直接传图识图分析、批量整理文档。
- **躺床上写代码 / 管服务器**：在手机全屏界面里直接跑 Termux 命令、写脚本、Git 提交、SSH 直连远程服务器。
- **硬核彩蛋——手机原地 4 秒自编译 App**：不需要电脑、不需要几个 GB 的 Android Studio，在手机 Termux 里 4 秒就能重新编译签名出这个 48.5 KB APK。

---

## 🆚 对比一下：为什么不用官方手机 App 或浏览器？

| 对比项 | 官方手机 App | 手机浏览器开 `localhost:4400` | **本项目（Antigravity Termux App）** |
| :--- | :---: | :---: | :---: |
| 读写手机本地文件 & 跑终端命令 | ❌ 仅限云端 | ✅ | ✅ **本地 + 云端通吃** |
| 完整桌面级 WebUI（传图/文件预览） | ⚠️ 功能精简 | ✅ | ✅ **完整体验** |
| 纯黑无地址栏真全屏 | ⚠️ 灰底夜间模式 | ❌ 强制保留网址栏 | ✅ **100% 无顶栏纯黑全屏** |
| 桌面点开自动启动 `agy --hub` | — | ❌ 需手动开 Termux | ✅ **自动后台拉起** |
| 自动获取 `#t=` Token 免粘贴 | — | ❌ 每次换 Token 都要手动贴 | ✅ **v3.0 内存直传全自动登录** |
| 安装包体积 | 数十 MB | — | ✅ **48.5 KB（零第三方依赖）** |

---

## 🚀 2 步傻瓜上手（小白直接抄作业）

> 前提：手机已安装 [Termux](https://f-droid.org/packages/com.termux/)（推荐从 F-Droid 或 GitHub Releases 安装，勿用已停更的 Play 商店旧版）。

### 第 1 步：在 Termux 里粘贴执行一次初始化命令

```bash
# 1. 安装 Google 官方原生 android_arm64 版 agy CLI
curl -fsSL https://antigravity.google/cli/install.sh | bash

# 2. 开启 Termux 外部调用权限（允许 App 自动在后台拉起 agy --hub 并取回 Token）
mkdir -p ~/.termux
grep -q '^allow-external-apps *= *true' ~/.termux/termux.properties 2>/dev/null \
  || echo 'allow-external-apps = true' >> ~/.termux/termux.properties
termux-reload-settings
```

<details>
<summary>📌 可选推荐：打通手机共享存储（让 AI 能直接读 Download / 相册 / 微信保存的文件）</summary>

```bash
termux-setup-storage
mkdir -p ~/storage/downloads/agy_work
ln -s ~/storage/downloads/agy_work ~/work
```
> 建议在手机系统设置里将 **Termux 省电策略设为「无限制 / 允许后台运行」**（无需长期开启通知栏的 `Acquire wakelock` 唤醒锁，空闲待机几乎不耗电）。

</details>

### 第 2 步：下载安装 48.5 KB APK，点开即用！

1. 前往 **[GitHub Releases](https://github.com/GUKOORI/antigravity-termux-app/releases/latest)** 下载最新的 `Antigravity-v3.0.apk` 并安装。
2. 桌面点开 **Antigravity** 图标，首次弹窗点击 **允许「在 Termux 环境中运行命令」**。
3. 等待 2～3 秒自动拉起并认证，**直接进入纯黑无地址栏全屏界面**！（如果尚未登录过 Google 账号，界面会自动弹出浏览器登录按钮引导。）

---

## 🛠️ 进阶：在手机 Termux 里 4 秒亲自编译这个 APK

不想装现成包、想改图标配色或亲自体验无电脑编安卓 App？只需在 Termux 里执行：

```bash
# 安装 Termux 官方原生 ARM64 编译工具链（无需 Android Studio / Gradle）
apt-get update -y
apt-get install -y aapt aapt2 d8 apksigner openjdk-21

# 克隆并一键编译、对齐、签名、校验（首次会自动下载 API 34 android.jar）
git clone https://github.com/GUKOORI/antigravity-termux-app.git
cd antigravity-termux-app
./scripts/build.sh
```
约 4 秒后就会在当前目录生成签名好的 `Antigravity.apk`（约 48 KB）。

> **升级提示**：如果此前装过他人/CI 签名的 APK 而改为本机自编译（或反之），因签名证书不同，先卸载旧版再安装即可。

---

<details>
<summary>📁 项目目录结构与技术避坑原理（开发者可展开查看）</summary>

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
│       ├── MainActivity.java                # 全屏 WebView + 一键自动拉起与 Token 登录
│       └── TermuxResultReceiver.java        # 私有 PendingIntent 回调接收 Termux stdout
├── scripts/
│   ├── build.sh                             # Termux 一键本地编译、对齐、签名、校验脚本
│   ├── generate_icon.py                     # 67 行纯 Python 标准库图标生成器
│   └── start-agy-hub.sh                     # 独立终端启动脚本（v3.0 App 已内置，无需手动拷贝）
└── .github/workflows/build.yml              # GitHub Actions 自动编译校验流水线
```

### 踩坑与实现细节
1. **Token 内存直传不落盘**：v3.0 通过 Termux 官方 `com.termux.RUN_COMMAND_PENDING_INTENT` 配合显式私有广播接收器（`android:exported="false"`）直接在内存中接收 stdout，Token 不会写入 `/sdcard`，也完全不受 Android 10–16 后台启动 Activity 限制。
2. **为什么编译临时目录要放 `$HOME/.cache`？**：Android 共享存储（`/sdcard/Download`）在 FUSE 层遍历目录时可能返回重复条目，直接在其下编译会导致 `d8` 报 `defined multiple times`。将构建中间目录放在 Termux 内部存储并用 `sort -u` 去重可彻底规避。
3. **为什么要先切 `about:blank` 再加载 `#t=...`？**：WebView 停留在 `http://localhost:4400/` 时，直接 `loadUrl("http://localhost:4400/#t=...")` 会被视为同页锚点跳转而不重新加载 `main.js`，先切空白页延迟 120ms 再跳转可强制完整重载并持久化 CSRF Cookie。
4. **微信 / QQ 文件读取**：Android 11+ 沙盒锁死 `Android/data/`，在微信/QQ 里点一下 **「保存到手机」**（存入 `Download/WeiXin/` 或 `Download/QQ/`）即可被本地 Agent 直接读取。

</details>

---

## 📄 开源协议

本项目基于 [MIT License](LICENSE) 开源，欢迎 Star、Fork 或在 Issue 中交流玩法！
