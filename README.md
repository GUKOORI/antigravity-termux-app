# Antigravity Termux App

> 把 Google Antigravity CLI（`agy --hub`）装进 Android 手机，并在手机本地 4 秒零依赖自编译一个 **45 KB** 的无地址栏全屏轻量 App！

## ✨ 特性亮点

- **极简轻量**：纯原生 Android WebView（零第三方库），成品 APK 仅 **45 KB**。
- **100% 无地址栏全屏**：深色沉浸启动页与状态栏，不闪白屏，支持文件上传、Cookie 持久化、返回键历史与双击防误触退出。
- **自动拉起 `agy --hub`**：打开 App 自动检测 `127.0.0.1:4400`；若未启动，自动通过 Termux `RUN_COMMAND` 接口在后台静默拉起 `agy --hub` 并等待就绪。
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
│   │   └── xml/network_security_config.xml  # 允许 localhost 明文 HTTP
│   └── src/com/local/antigravity/
│       └── MainActivity.java                # 全屏 WebView + 自动拉起 Termux + 首次认证引导
├── scripts/
│   ├── build.sh                             # Termux 一键本地编译、对齐、签名、校验脚本
│   ├── generate_icon.py                     # 纯 Python 标准库图标生成器（可自定义配色）
│   └── start-agy-hub.sh                     # Termux 后台自动拉起 agy --hub 脚本
├── release/
│   └── Antigravity-v2.1.apk                 # 已签名成品包（45 KB，支持 Android 7.0+）
├── LICENSE
└── README.md
```

---

## 🚀 快速上手

### 1. 在手机 Termux 中安装原生 `agy`
```bash
curl -fsSL https://antigravity.google/cli/install.sh | bash
```
安装完成后配置存储权限与工作区（可选）：
```bash
termux-setup-storage
mkdir -p ~/storage/downloads/agy_work
ln -s ~/storage/downloads/agy_work ~/work
```

### 2. 配置 Termux 自动拉起 `agy --hub`
1. 开启 Termux 外部应用调用权限：
   编辑 `~/.termux/termux.properties`，取消注释并设为：
   ```properties
   allow-external-apps = true
   ```
   然后刷新配置：
   ```bash
   termux-reload-settings
   ```
2. 拷贝启动脚本并赋予可执行权限：
   ```bash
   cp scripts/start-agy-hub.sh ~/.termux/start-agy-hub.sh
   chmod +x ~/.termux/start-agy-hub.sh
   ```
3. 在手机系统设置里将 **Termux 的省电策略设为「无限制 / 允许后台运行」**（无需长期开启通知栏的 `Acquire wakelock` 唤醒锁，平时待机几乎不耗电）。

### 3. 安装 APK 并完成首次认证
1. 直接安装 `release/Antigravity-v2.1.apk`（或自行用下方脚本重新编译）。
2. 首次打开时若提示缺少 CSRF Cookie（`Missing LS CSRF token cookie`）：
   - 复制 Termux 运行 `agy --hub` 时打印的 `Open in your browser:` 后面的完整链接（形如 `http://localhost:4400/#t=xxxxxxxx...`）。
   - 粘贴进 App 提示页的输入框，点击 **「打开链接」** 即可自动保存 Cookie 并进入纯全屏界面。
   - 若后续重启 `agy --hub` 更换了新 token，再粘贴一次新链接即可。

---

## 🛠️ 如何在手机 Termux 上自行编译 APK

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
3. 编译产物会输出到当前目录的 `Antigravity.apk`（约 45 KB）。

---

## 💡 常见问题与避坑指南

1. **为什么编译脚本要把临时文件放在 `$HOME/.cache`？**  
   Android 共享存储（`/sdcard/Download`）在 FUSE 层遍历时可能返回重复的目录项，直接在其下编译会导致 `d8` 报 `defined multiple times`。把中间构建目录放到 Termux 内部存储可彻底规避。
2. **微信 / QQ 接收的文件为什么读不到？**  
   Android 11+ 沙盒限制了 `Android/data/` 访问权限。在微信或 QQ 中点一下 **「保存到手机」**（存入 `Download/WeiXin/` 或 `Download/QQ/`）后即可直接读取。
3. **为什么要先切 `about:blank` 再加载 `#t=...`？**  
   WebView 停留在 `http://localhost:4400/` 时，直接 `loadUrl("http://localhost:4400/#t=...")` 会被视为同页锚点跳转而不重新加载 `main.js`，先切空白页再跳转可强制完整重载以写入认证 Cookie。

---

## 📄 开源协议

本项目基于 [MIT License](LICENSE) 开源。
