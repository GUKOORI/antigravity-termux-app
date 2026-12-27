# Antigravity Termux App

> 把 Google Antigravity CLI（`agy --hub`）装进 Android 手机，并在手机本地 4 秒零依赖自编译一个 **~48 KB** 的无地址栏全屏轻量 App——**v3.0 现已支持一键自动拉起服务 + 自动获取 Token 登录，彻底告别手动复制粘贴！**

## ✨ 特性亮点

- **真·傻瓜一键登录（v3.0 新增）**：打开 App 自动在 Termux 后台运行 `agy --hub`，通过 Termux 官方 `RUN_COMMAND` + 私有 `PendingIntent` 内存直传抓取 `http://localhost:4400/#t=<token>` 并自动完成 Cookie 认证——**不用手动复制脚本、不用手敲 `agy --hub`、不用手动粘贴 Token！**
- **智能容错与接管**：Token 失效或检测到手动启动的旧进程时，自动静默重启 `agy --hub` 刷新 Token；首次未装 `agy` 或未登录 Google 账号时，界面直接提供「一键复制命令 / 打开 Termux / 去浏览器登录」引导按钮。
- **极简轻量**：纯原生 Android WebView（零第三方库），成品 APK 仅约 **48 KB**。
- **100% 无地址栏全屏**：深色沉浸启动页与状态栏，不闪白屏，支持文件上传、Cookie 持久化、返回键历史与双击防误触退出。
- **本地 + 云端通吃**：既能操作 Antigravity 云端项目，又能直接读写手机本地共享存储（`Download`、相册、微信/QQ 保存的文件）和跑 Termux 终端命令。
- **纯手机本地编译**：无需电脑、无需 Android Studio、无需 Gradle，直接用 Termux 仓库自带的 `aapt2` / `javac` / `d8` / `zipalign` / `apksigner` 几秒出包。

---

## 📁 目录结构

```text
antigravity-termux-app/
├── app/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── mipmap-xxxhdpi/ic_launcher.png   # 专属深色星轨图标
│   │   ├── values/styles.xml
│   │   └── xml/network_security_config.xml  # 仅放行 localhost / 127.0.0.1 明文 HTTP
│   └── src/com/local/antigravity/
│       ├── MainActivity.java                # 全屏 WebView + 一键自动拉起与 Token 登录
│       └── TermuxResultReceiver.java        # 私有 PendingIntent 回调接收 Termux stdout
├── scripts/
│   ├── build.sh                             # Termux 一键本地编译、对齐、签名、校验脚本
│   ├── generate_icon.py                     # 纯 Python 标准库图标生成器（可自定义配色）
│   └── start-agy-hub.sh                     # 独立终端启动辅助脚本（v3.0 App 已内置，无需手动拷贝）
├── .github/workflows/build.yml              # GitHub Actions 自动编译与校验流水线
├── release/
│   └── Antigravity-v2.1.apk                 # 历史版本存档（最新版请见 GitHub Releases）
├── LICENSE
└── README.md
```

---

## 🚀 傻瓜式快速上手（只需 2 步）

### 第 1 步：在手机 Termux 里装好 `agy` 并开启外部调用（仅需执行一次）

```bash
# 1. 安装原生 android_arm64 版 agy CLI
curl -fsSL https://antigravity.google/cli/install.sh | bash

# 2. 开启 Termux 外部应用调用权限（App 才能自动拉起 agy --hub 并取回 Token）
mkdir -p ~/.termux
grep -q '^allow-external-apps *= *true' ~/.termux/termux.properties 2>/dev/null \
  || echo 'allow-external-apps = true' >> ~/.termux/termux.properties
termux-reload-settings
```

可选：打通手机共享存储目录（方便读写 Download / 相册 / 微信保存的文件）：
```bash
termux-setup-storage
mkdir -p ~/storage/downloads/agy_work
ln -s ~/storage/downloads/agy_work ~/work
```
> 建议在手机系统设置里将 **Termux 的省电策略设为「无限制 / 允许后台运行」**（无需长期开启通知栏的 `Acquire wakelock` 唤醒锁，平时待机几乎不耗电）。

### 第 2 步：安装 APK，点开即用！

1. 从 [GitHub Releases](https://github.com/GUKOORI/antigravity-termux-app/releases) 下载最新 APK 安装（或在手机 Termux 里用下方 4 秒自编译脚本现编）。
2. 点桌面图标打开 App，首次弹窗允许 **「在 Termux 环境中运行命令」** 权限。
3. **完成！** App 会自动在后台执行 `agy --hub` → 抓取 `#t=<token>` → 自动重载写入 Cookie → 秒进纯黑全屏界面。

---

## 🛠️ 如何在手机 Termux 上自行 4 秒编译 APK

1. 安装基础编译工具链（Termux 官方源原生提供 ARM64 版）：
   ```bash
   apt-get update -y
   apt-get install -y aapt aapt2 d8 apksigner openjdk-21
   ```
2. 一键编译并签名（脚本会自动下载 API 34 `android.jar` 并生成本地签名密钥）：
   ```bash
   chmod +x scripts/build.sh
   ./scripts/build.sh
   ```
3. 编译产物会输出到当前目录的 `Antigravity.apk`（约 48 KB）。

> **升级提示**：如果之前装过他人/CI 签名的 APK 而现在改为本机自编译（或反之），因签名证书不同，先卸载旧版再安装即可。

---

## 💡 原理与避坑指南

1. **Token 自动拉取安全吗？**  
   v3.0 使用 Termux 官方 `com.termux.RUN_COMMAND_PENDING_INTENT` 配合显式私有广播接收器（`android:exported="false"`）直接在内存中接收 stdout，**Token 不会写入 `/sdcard` 共享存储**，也不受 Android 10–16 后台启动 Activity 限制。
2. **为什么编译脚本要把临时文件放在 `$HOME/.cache`？**  
   Android 共享存储（`/sdcard/Download`）在 FUSE 层遍历时可能返回重复的目录项，直接在其下编译会导致 `d8` 报 `defined multiple times`。把中间构建目录放到 Termux 内部存储可彻底规避。
3. **微信 / QQ 接收的文件为什么读不到？**  
   Android 11+ 沙盒限制了 `Android/data/` 访问权限。在微信或 QQ 中点一下 **「保存到手机」**（存入 `Download/WeiXin/` 或 `Download/QQ/`）后即可直接读取。
4. **为什么要先切 `about:blank` 再加载 `#t=...`？**  
   WebView 停留在 `http://localhost:4400/` 时，直接 `loadUrl("http://localhost:4400/#t=...")` 会被视为同页锚点跳转而不重新加载 `main.js`，先切空白页再跳转可强制完整重载以写入认证 Cookie。

---

## 📄 开源协议

本项目基于 [MIT License](LICENSE) 开源。
