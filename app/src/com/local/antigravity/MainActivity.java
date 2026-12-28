package com.local.antigravity;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.InetSocketAddress;
import java.net.Socket;

public class MainActivity extends Activity {
    private static final String PRIMARY_URL = "http://localhost:4400";
    private static final String FALLBACK_URL = "http://127.0.0.1:4400";
    private static final String TERMUX_PKG = "com.termux";
    private static final String TERMUX_PERM = "com.termux.permission.RUN_COMMAND";
    private static final String TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash";
    private static final String TERMUX_HOME = "/data/data/com.termux/files/home";
    private static final int FILE_CHOOSER_REQUEST_CODE = 1001;
    private static final int TERMUX_PERM_REQUEST_CODE = 1002;
    private static final long TERMUX_CALLBACK_TIMEOUT_MS = 35000L;

    private static final String SETUP_ALLOW_EXTERNAL_CMD =
            "mkdir -p ~/.termux && (grep -q '^allow-external-apps *= *true' ~/.termux/termux.properties 2>/dev/null "
                    + "|| echo 'allow-external-apps = true' >> ~/.termux/termux.properties) && termux-reload-settings";
    private static final String INSTALL_AGY_CMD =
            "curl -fsSL https://antigravity.google/cli/install.sh | bash";

    // Self-contained Termux launcher (v3.1):
    // 1) Checks `agy login --status`; if not signed in, runs `agy login` (with --no-browser fallback)
    //    and returns AUTH_URL + AUTH_MODE (CALLBACK or CODE) so the app opens Chrome Custom Tab.
    // 2) Starts `agy --hub` (if needed or on restart), captures #t=<token>, and returns TOKEN_URL.
    private static final String AUTO_LOGIN_BASH_SCRIPT =
            "export HOME=\"/data/data/com.termux/files/home\"\n"
                    + "export PREFIX=\"/data/data/com.termux/files/usr\"\n"
                    + "export PATH=\"$HOME/.local/bin:$HOME/.agy/bin:$PREFIX/bin:$PATH\"\n"
                    + "MODE=\"${1:-auto}\"\n"
                    + "LOG=\"$HOME/.cache/agy-hub.log\"\n"
                    + "PIDFILE=\"$HOME/.cache/agy-hub.pid\"\n"
                    + "AUTH_LOG=\"$HOME/.cache/agy-auth.log\"\n"
                    + "AUTH_PIDFILE=\"$HOME/.cache/agy-auth.pid\"\n"
                    + "AUTH_FIFO=\"$HOME/.cache/agy-auth.fifo\"\n"
                    + "mkdir -p \"$HOME/.cache\"\n"
                    + "ESC=$(printf '\\033')\n"
                    + "strip_ansi() {\n"
                    + "  sed \"s/${ESC}\\[[0-9;]*[a-zA-Z]//g\" \"$1\" | tr -d '\\r'\n"
                    + "}\n"
                    + "find_token() {\n"
                    + "  [ -f \"$LOG\" ] || return 1\n"
                    + "  strip_ansi \"$LOG\" | grep -Eo 'http://(localhost|127\\.0\\.0\\.1):4400/#t=[^[:space:]\"'\\''<>]+' | tail -n 1\n"
                    + "}\n"
                    + "find_auth() {\n"
                    + "  [ -f \"$1\" ] || return 1\n"
                    + "  strip_ansi \"$1\" | grep -Eo 'https://accounts\\.google\\.com/[^[:space:]\"'\\''<>]+' | tail -n 1\n"
                    + "}\n"
                    + "port_open() {\n"
                    + "  (: < /dev/tcp/127.0.0.1/4400) 2>/dev/null\n"
                    + "}\n"
                    + "stop_by_arg() {\n"
                    + "  local pf=\"$1\" pat=\"$2\"\n"
                    + "  if [ -f \"$pf\" ]; then\n"
                    + "    OLD_PID=$(cat \"$pf\" 2>/dev/null || true)\n"
                    + "    [ -n \"$OLD_PID\" ] && kill \"$OLD_PID\" 2>/dev/null || true\n"
                    + "    rm -f \"$pf\"\n"
                    + "  fi\n"
                    + "  for p in /proc/[0-9]*; do\n"
                    + "    pid=\"${p#/proc/}\"\n"
                    + "    [ \"$pid\" = \"$$\" ] && continue\n"
                    + "    cmd=\"$(tr '\\0' ' ' < \"$p/cmdline\" 2>/dev/null || true)\"\n"
                    + "    case \"$cmd\" in\n"
                    + "      *agy*\" $pat\"*)\n"
                    + "        case \"$cmd\" in\n"
                    + "          *\"/bash \"*|*\"bash -c\"*) ;;\n"
                    + "          *) kill \"$pid\" 2>/dev/null || true ;;\n"
                    + "        esac\n"
                    + "        ;;\n"
                    + "    esac\n"
                    + "  done\n"
                    + "}\n"
                    + "start_oauth_login() {\n"
                    + "  stop_by_arg \"$AUTH_PIDFILE\" \"login\"\n"
                    + "  rm -f \"$AUTH_FIFO\"\n"
                    + "  mkfifo \"$AUTH_FIFO\"\n"
                    + "  : > \"$AUTH_LOG\"\n"
                    + "  nohup \"$AGY_BIN\" login <> \"$AUTH_FIFO\" > \"$AUTH_LOG\" 2>&1 &\n"
                    + "  APID=$!\n"
                    + "  echo \"$APID\" > \"$AUTH_PIDFILE\"\n"
                    + "  disown \"$APID\" 2>/dev/null || true\n"
                    + "  k=0\n"
                    + "  while [ \"$k\" -lt 32 ]; do\n"
                    + "    A=\"$(find_auth \"$AUTH_LOG\" || true)\"\n"
                    + "    if [ -n \"$A\" ]; then\n"
                    + "      case \"$A\" in\n"
                    + "        *localhost*|*127.0.0.1*) echo \"AUTH_MODE=CALLBACK\" ;;\n"
                    + "        *) echo \"AUTH_MODE=CODE\" ;;\n"
                    + "      esac\n"
                    + "      echo \"AUTH_URL=$A\"\n"
                    + "      exit 0\n"
                    + "    fi\n"
                    + "    kill -0 \"$APID\" 2>/dev/null || break\n"
                    + "    sleep 0.25\n"
                    + "    k=$((k + 1))\n"
                    + "  done\n"
                    + "  stop_by_arg \"$AUTH_PIDFILE\" \"login\"\n"
                    + "  rm -f \"$AUTH_FIFO\"\n"
                    + "  mkfifo \"$AUTH_FIFO\"\n"
                    + "  : > \"$AUTH_LOG\"\n"
                    + "  nohup \"$AGY_BIN\" login --no-browser <> \"$AUTH_FIFO\" > \"$AUTH_LOG\" 2>&1 &\n"
                    + "  APID=$!\n"
                    + "  echo \"$APID\" > \"$AUTH_PIDFILE\"\n"
                    + "  disown \"$APID\" 2>/dev/null || true\n"
                    + "  k=0\n"
                    + "  while [ \"$k\" -lt 32 ]; do\n"
                    + "    A=\"$(find_auth \"$AUTH_LOG\" || true)\"\n"
                    + "    if [ -n \"$A\" ]; then\n"
                    + "      echo \"AUTH_MODE=CODE\"\n"
                    + "      echo \"AUTH_URL=$A\"\n"
                    + "      exit 0\n"
                    + "    fi\n"
                    + "    if ! kill -0 \"$APID\" 2>/dev/null; then\n"
                    + "      echo \"ERR=LOGIN_EXITED\"\n"
                    + "      tail -n 6 \"$AUTH_LOG\" 2>/dev/null || true\n"
                    + "      exit 1\n"
                    + "    fi\n"
                    + "    sleep 0.25\n"
                    + "    k=$((k + 1))\n"
                    + "  done\n"
                    + "  echo \"ERR=LOGIN_TIMEOUT\"\n"
                    + "  tail -n 6 \"$AUTH_LOG\" 2>/dev/null || true\n"
                    + "  exit 1\n"
                    + "}\n"
                    + "AGY_BIN=\"$(command -v agy 2>/dev/null || true)\"\n"
                    + "if [ -z \"$AGY_BIN\" ]; then\n"
                    + "  echo \"ERR=AGY_NOT_FOUND\"\n"
                    + "  exit 127\n"
                    + "fi\n"
                    + "if [ \"$MODE\" = \"login\" ]; then\n"
                    + "  start_oauth_login\n"
                    + "fi\n"
                    + "if [ \"$MODE\" = \"verify_login\" ]; then\n"
                    + "  APID=\"$(cat \"$AUTH_PIDFILE\" 2>/dev/null || true)\"\n"
                    + "  if ! grep -q '^Signed in as ' \"$AUTH_LOG\" 2>/dev/null && ! \"$AGY_BIN\" login --status >/dev/null 2>&1; then\n"
                    + "    v=0\n"
                    + "    while [ \"$v\" -lt 72 ]; do\n"
                    + "      if grep -q '^Signed in as ' \"$AUTH_LOG\" 2>/dev/null; then\n"
                    + "        break\n"
                    + "      fi\n"
                    + "      if [ -n \"$APID\" ] && ! kill -0 \"$APID\" 2>/dev/null; then\n"
                    + "        break\n"
                    + "      fi\n"
                    + "      sleep 0.25\n"
                    + "      v=$((v + 1))\n"
                    + "    done\n"
                    + "  fi\n"
                    + "  if ! \"$AGY_BIN\" login --status >/dev/null 2>&1; then\n"
                    + "    A=\"$(find_auth \"$AUTH_LOG\" || true)\"\n"
                    + "    if [ -n \"$A\" ]; then\n"
                    + "      case \"$A\" in\n"
                    + "        *localhost*|*127.0.0.1*) echo \"AUTH_MODE=CALLBACK\" ;;\n"
                    + "        *) echo \"AUTH_MODE=CODE\" ;;\n"
                    + "      esac\n"
                    + "      echo \"AUTH_URL=$A\"\n"
                    + "      exit 0\n"
                    + "    fi\n"
                    + "    start_oauth_login\n"
                    + "  fi\n"
                    + "elif [ \"$MODE\" = \"restart\" ] || ! port_open; then\n"
                    + "  if ! \"$AGY_BIN\" login --status >/dev/null 2>&1; then\n"
                    + "    start_oauth_login\n"
                    + "  fi\n"
                    + "fi\n"
                    + "if [ \"$MODE\" = \"restart\" ]; then\n"
                    + "  stop_by_arg \"$PIDFILE\" \"--hub\"\n"
                    + "  for i in 1 2 3 4 5 6 7 8; do\n"
                    + "    port_open || break\n"
                    + "    sleep 0.25\n"
                    + "  done\n"
                    + "elif port_open; then\n"
                    + "  T=\"$(find_token || true)\"\n"
                    + "  if [ -n \"$T\" ]; then\n"
                    + "    echo \"TOKEN_URL=$T\"\n"
                    + "    exit 0\n"
                    + "  fi\n"
                    + "  echo \"STATUS=RUNNING_NO_LOG\"\n"
                    + "  exit 0\n"
                    + "fi\n"
                    + ": > \"$LOG\"\n"
                    + "cd \"$HOME/work\" 2>/dev/null || cd \"$HOME\"\n"
                    + "nohup \"$AGY_BIN\" --hub > \"$LOG\" 2>&1 < /dev/null &\n"
                    + "PID=$!\n"
                    + "echo \"$PID\" > \"$PIDFILE\"\n"
                    + "disown \"$PID\" 2>/dev/null || true\n"
                    + "i=0\n"
                    + "while [ \"$i\" -lt 60 ]; do\n"
                    + "  T=\"$(find_token || true)\"\n"
                    + "  if [ -n \"$T\" ]; then\n"
                    + "    j=0\n"
                    + "    while [ \"$j\" -lt 12 ]; do\n"
                    + "      port_open && break\n"
                    + "      sleep 0.25\n"
                    + "      j=$((j + 1))\n"
                    + "    done\n"
                    + "    echo \"TOKEN_URL=$T\"\n"
                    + "    exit 0\n"
                    + "  fi\n"
                    + "  A=\"$(find_auth \"$LOG\" || true)\"\n"
                    + "  if [ -n \"$A\" ]; then\n"
                    + "    echo \"AUTH_MODE=CALLBACK\"\n"
                    + "    echo \"AUTH_URL=$A\"\n"
                    + "    exit 0\n"
                    + "  fi\n"
                    + "  if ! kill -0 \"$PID\" 2>/dev/null; then\n"
                    + "    echo \"ERR=EXITED\"\n"
                    + "    tail -n 6 \"$LOG\" 2>/dev/null || true\n"
                    + "    exit 1\n"
                    + "  fi\n"
                    + "  sleep 0.25\n"
                    + "  i=$((i + 1))\n"
                    + "done\n"
                    + "if port_open; then\n"
                    + "  echo \"STATUS=RUNNING_NO_TOKEN\"\n"
                    + "  exit 0\n"
                    + "fi\n"
                    + "echo \"ERR=TIMEOUT\"\n"
                    + "tail -n 6 \"$LOG\" 2>/dev/null || true\n"
                    + "exit 1\n";

    // Feeds an OAuth authorization code directly into `agy login`'s FIFO stdin (bypasses Termux TUI paste bugs)
    private static final String SUBMIT_AUTH_CODE_BASH_SCRIPT =
            "export HOME=\"/data/data/com.termux/files/home\"\n"
                    + "export PREFIX=\"/data/data/com.termux/files/usr\"\n"
                    + "export PATH=\"$HOME/.local/bin:$HOME/.agy/bin:$PREFIX/bin:$PATH\"\n"
                    + "CODE=\"$1\"\n"
                    + "AUTH_FIFO=\"$HOME/.cache/agy-auth.fifo\"\n"
                    + "AUTH_LOG=\"$HOME/.cache/agy-auth.log\"\n"
                    + "AGY_BIN=\"$(command -v agy 2>/dev/null || true)\"\n"
                    + "if [ -z \"$AGY_BIN\" ]; then\n"
                    + "  echo \"ERR=AGY_NOT_FOUND\"\n"
                    + "  exit 127\n"
                    + "fi\n"
                    + "if \"$AGY_BIN\" login --status >/dev/null 2>&1; then\n"
                    + "  echo \"STATUS=LOGIN_OK\"\n"
                    + "  exit 0\n"
                    + "fi\n"
                    + "if [ ! -p \"$AUTH_FIFO\" ]; then\n"
                    + "  echo \"ERR=NO_AUTH_SESSION\"\n"
                    + "  exit 1\n"
                    + "fi\n"
                    + "(printf '%s\\n' \"$CODE\" > \"$AUTH_FIFO\") >/dev/null 2>&1 &\n"
                    + "WPID=$!\n"
                    + "i=0\n"
                    + "while [ \"$i\" -lt 40 ]; do\n"
                    + "  if \"$AGY_BIN\" login --status >/dev/null 2>&1; then\n"
                    + "    kill \"$WPID\" 2>/dev/null || true\n"
                    + "    echo \"STATUS=LOGIN_OK\"\n"
                    + "    exit 0\n"
                    + "  fi\n"
                    + "  sleep 0.25\n"
                    + "  i=$((i + 1))\n"
                    + "done\n"
                    + "kill \"$WPID\" 2>/dev/null || true\n"
                    + "echo \"ERR=LOGIN_VERIFY_FAILED\"\n"
                    + "tail -n 6 \"$AUTH_LOG\" 2>/dev/null || true\n"
                    + "exit 1\n";

    private static volatile MainActivity activeInstance;
    private static int requestSeq = 100;

    private WebView webView;
    private ScrollView overlayScroll;
    private LinearLayout loadingOverlay;
    private ProgressBar spinner;
    private TextView statusText;
    private TextView debugText;
    private Button cancelWaitBtn;

    // OAuth Web Login section (opens Chrome Custom Tab + native Android code input fallback)
    private LinearLayout oauthSection;
    private Button oauthLoginBtn;
    private EditText authCodeInput;
    private Button submitAuthCodeBtn;

    private Button oneClickLoginBtn;
    private Button googleLoginTriggerBtn;
    private LinearLayout helperRow;
    private Button copyCmdBtn;
    private Button openTermuxBtn;
    private EditText urlInput;
    private LinearLayout manualRow;
    private Button chromeFallbackBtn;

    private ValueCallback<Uri[]> filePathCallback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StringBuilder errorLog = new StringBuilder();

    private long lastBackPressTime = 0;
    private boolean triedFallback = false;
    private boolean appRendered = false;
    private boolean autoTokenAttempted = false;
    private boolean autoRestartAttempted = false;
    private boolean waitingForOAuthReturn = false;
    private boolean allowAutoOpenOAuthBrowser = true;
    private int pendingRequestId = -1;
    private String pendingMode = "auto";
    private String pendingAuthUrl = null;
    private String pendingAuthMode = "CALLBACK";
    private String copyCmdPayload = SETUP_ALLOW_EXTERNAL_CMD;
    private Runnable callbackTimeoutRunnable;

    public static void dispatchTermuxResult(
            int requestId, String stdout, String stderr, int exitCode, String errmsg) {
        MainActivity inst = activeInstance;
        if (inst != null) {
            inst.handler.post(() -> inst.onTermuxResult(requestId, stdout, stderr, exitCode, errmsg));
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeInstance = this;

        Window window = getWindow();
        window.setStatusBarColor(Color.parseColor("#121212"));
        window.setNavigationBarColor(Color.parseColor("#121212"));

        WebView.setWebContentsDebuggingEnabled(true);

        float d = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#121212"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#121212"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        // Overlay for loading, auto-login, OAuth web login, onboarding, and manual fallback
        overlayScroll = new ScrollView(this);
        overlayScroll.setFillViewport(true);
        overlayScroll.setBackgroundColor(Color.parseColor("#121212"));

        loadingOverlay = new LinearLayout(this);
        loadingOverlay.setOrientation(LinearLayout.VERTICAL);
        loadingOverlay.setGravity(Gravity.CENTER);
        int pad = (int) (24 * d);
        loadingOverlay.setPadding(pad, pad, pad, pad);

        spinner = new ProgressBar(this);
        loadingOverlay.addView(spinner);

        statusText = new TextView(this);
        statusText.setText("正在连接本地 Antigravity (4400)...");
        statusText.setTextColor(Color.parseColor("#E5E7EB"));
        statusText.setTextSize(15);
        statusText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        stParams.topMargin = (int) (16 * d);
        loadingOverlay.addView(statusText, stParams);

        debugText = new TextView(this);
        debugText.setTextColor(Color.parseColor("#F87171"));
        debugText.setTextSize(12);
        debugText.setGravity(Gravity.CENTER);
        debugText.setVisibility(View.GONE);
        LinearLayout.LayoutParams dbgParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        dbgParams.topMargin = (int) (10 * d);
        loadingOverlay.addView(debugText, dbgParams);

        // Quick escape button shown during verify_login wait if user cancelled browser sign-in
        cancelWaitBtn = makeStyledButton("我没登录 / 立即返回", "#1F2937", "#9CA3AF", d);
        cancelWaitBtn.setVisibility(View.GONE);
        cancelWaitBtn.setOnClickListener(v -> {
            pendingRequestId = -1;
            cancelCallbackTimeout();
            showControlPanel(
                    "已取消自动等待\n点击下方按钮可继续打开 Google 登录页或一键启动",
                    false,
                    pendingAuthUrl != null && !pendingAuthUrl.isEmpty());
        });
        LinearLayout.LayoutParams cwParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cwParams.topMargin = (int) (18 * d);
        loadingOverlay.addView(cancelWaitBtn, cwParams);

        // OAuth web sign-in card (Chrome Custom Tab + native Android code paste box)
        oauthSection = new LinearLayout(this);
        oauthSection.setOrientation(LinearLayout.VERTICAL);
        oauthSection.setVisibility(View.GONE);
        LinearLayout.LayoutParams osParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        osParams.topMargin = (int) (18 * d);

        oauthLoginBtn = makeStyledButton("🌐 打开浏览器完成 Google 登录", "#059669", "#FFFFFF", d);
        oauthLoginBtn.setOnClickListener(v -> {
            if (pendingAuthUrl != null && !pendingAuthUrl.isEmpty()) {
                waitingForOAuthReturn = true;
                openInChromeCustomTab(pendingAuthUrl);
            } else {
                allowAutoOpenOAuthBrowser = true;
                requestTermuxAutoLogin("login", "正在获取 Google 登录链接...");
            }
        });
        oauthSection.addView(oauthLoginBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        authCodeInput = new EditText(this);
        authCodeInput.setHint("若浏览器显示授权码/验证码，直接粘贴到这里（原生输入，不卡 TUI）");
        authCodeInput.setHintTextColor(Color.parseColor("#6B7280"));
        authCodeInput.setTextColor(Color.parseColor("#F3F4F6"));
        authCodeInput.setBackgroundColor(Color.parseColor("#1F2937"));
        authCodeInput.setTextSize(13);
        authCodeInput.setSingleLine(true);
        authCodeInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        int codePad = (int) (12 * d);
        authCodeInput.setPadding(codePad, codePad, codePad, codePad);
        LinearLayout.LayoutParams acParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        acParams.topMargin = (int) (12 * d);
        oauthSection.addView(authCodeInput, acParams);

        submitAuthCodeBtn = makeStyledButton("✅ 提交验证码并自动进入", "#0D9488", "#FFFFFF", d);
        submitAuthCodeBtn.setOnClickListener(v -> {
            String code = authCodeInput.getText().toString().trim();
            if (code.isEmpty()) {
                Toast.makeText(this, "请先粘贴浏览器给出的验证码", Toast.LENGTH_SHORT).show();
                return;
            }
            submitOAuthCodeToTermux(code);
        });
        LinearLayout.LayoutParams scParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        scParams.topMargin = (int) (8 * d);
        oauthSection.addView(submitAuthCodeBtn, scParams);

        loadingOverlay.addView(oauthSection, osParams);

        // Primary one-click login button
        oneClickLoginBtn = makeStyledButton("⚡ 一键启动并自动登录", "#2563EB", "#FFFFFF", d);
        oneClickLoginBtn.setVisibility(View.GONE);
        oneClickLoginBtn.setOnClickListener(v -> {
            autoTokenAttempted = true;
            autoRestartAttempted = true;
            allowAutoOpenOAuthBrowser = true;
            requestTermuxAutoLogin("restart", "正在一键启动 agy --hub 并拉取 Token...");
        });
        LinearLayout.LayoutParams ocParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        ocParams.topMargin = (int) (16 * d);
        loadingOverlay.addView(oneClickLoginBtn, ocParams);

        // Dedicated trigger for Google OAuth web sign-in
        googleLoginTriggerBtn = makeStyledButton("🔑 网页登录 / 切换 Google 账号", "#1E3A8A", "#DBEAFE", d);
        googleLoginTriggerBtn.setVisibility(View.GONE);
        googleLoginTriggerBtn.setOnClickListener(v -> {
            allowAutoOpenOAuthBrowser = true;
            requestTermuxAutoLogin("login", "正在生成 Google 网页登录链接...");
        });
        LinearLayout.LayoutParams glParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        glParams.topMargin = (int) (10 * d);
        loadingOverlay.addView(googleLoginTriggerBtn, glParams);

        // Onboarding helper row: copy setup command + open Termux
        helperRow = new LinearLayout(this);
        helperRow.setOrientation(LinearLayout.HORIZONTAL);
        helperRow.setGravity(Gravity.CENTER);
        helperRow.setVisibility(View.GONE);

        copyCmdBtn = makeStyledButton("📋 复制 Termux 配置命令", "#1F2937", "#E5E7EB", d);
        copyCmdBtn.setOnClickListener(v -> copyToClipboard(copyCmdPayload, "已复制命令，请切到 Termux 粘贴执行一次"));
        LinearLayout.LayoutParams cpParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f);
        helperRow.addView(copyCmdBtn, cpParams);

        openTermuxBtn = makeStyledButton("打开 Termux", "#1F2937", "#93C5FD", d);
        openTermuxBtn.setOnClickListener(v -> openTermuxApp());
        LinearLayout.LayoutParams otParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        otParams.leftMargin = (int) (8 * d);
        helperRow.addView(openTermuxBtn, otParams);

        LinearLayout.LayoutParams hrParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hrParams.topMargin = (int) (10 * d);
        loadingOverlay.addView(helperRow, hrParams);

        // Manual fallback URL input
        urlInput = new EditText(this);
        urlInput.setHint("备选：手动粘贴 http://localhost:4400/#t=... 链接");
        urlInput.setHintTextColor(Color.parseColor("#6B7280"));
        urlInput.setTextColor(Color.parseColor("#F3F4F6"));
        urlInput.setBackgroundColor(Color.parseColor("#1F2937"));
        urlInput.setTextSize(13);
        urlInput.setSingleLine(true);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        int inputPad = (int) (12 * d);
        urlInput.setPadding(inputPad, inputPad, inputPad, inputPad);
        urlInput.setVisibility(View.GONE);
        LinearLayout.LayoutParams inParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        inParams.topMargin = (int) (18 * d);
        loadingOverlay.addView(urlInput, inParams);

        manualRow = new LinearLayout(this);
        manualRow.setOrientation(LinearLayout.HORIZONTAL);
        manualRow.setGravity(Gravity.CENTER);
        manualRow.setVisibility(View.GONE);

        Button openUrlBtn = makeStyledButton("打开手动链接", "#374151", "#F3F4F6", d);
        openUrlBtn.setOnClickListener(v -> {
            String customUrl = urlInput.getText().toString().trim();
            if (customUrl.isEmpty()) {
                startAutoFlow();
            } else {
                if (!customUrl.startsWith("http://") && !customUrl.startsWith("https://")) {
                    customUrl = "http://" + customUrl;
                }
                reloadApp(customUrl);
            }
        });
        LinearLayout.LayoutParams ouParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        manualRow.addView(openUrlBtn, ouParams);

        chromeFallbackBtn = makeStyledButton("Chrome 打开", "#374151", "#D1D5DB", d);
        chromeFallbackBtn.setOnClickListener(v -> openInChromeCustomTab(PRIMARY_URL));
        LinearLayout.LayoutParams cfParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        cfParams.leftMargin = (int) (8 * d);
        manualRow.addView(chromeFallbackBtn, cfParams);

        LinearLayout.LayoutParams mrParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        mrParams.topMargin = (int) (8 * d);
        loadingOverlay.addView(manualRow, mrParams);

        overlayScroll.addView(loadingOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        root.addView(overlayScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        String ua = settings.getUserAgentString();
        if (ua != null) {
            settings.setUserAgentString(ua.replace("; wv)", ")"));
        }

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return false;
                String host = uri.getHost();
                if ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)) {
                    return false;
                }
                openInChromeCustomTab(uri.toString());
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if ("about:blank".equals(url)) return;
                CookieManager.getInstance().flush();
                if (!appRendered && oneClickLoginBtn.getVisibility() != View.VISIBLE
                        && oauthSection.getVisibility() != View.VISIBLE) {
                    statusText.setText("页面已下载，正在初始化界面...");
                    scheduleRootCheck(0);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    String desc = error != null ? String.valueOf(error.getDescription()) : "unknown";
                    appendError("MainFrame error: " + desc);
                    if (!triedFallback) {
                        triedFallback = true;
                        statusText.setText("localhost 连接失败，尝试 127.0.0.1:4400...");
                        webView.loadUrl(FALLBACK_URL);
                    } else {
                        showControlPanel("无法连接到本地端口 4400\n点「一键启动并自动登录」自动拉起 Termux", false, false);
                    }
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
                if (request != null && errorResponse != null && request.isForMainFrame()) {
                    appendError("HTTP " + errorResponse.getStatusCode() + " on " + request.getUrl());
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (!appRendered && oneClickLoginBtn.getVisibility() != View.VISIBLE
                        && oauthSection.getVisibility() != View.VISIBLE) {
                    String cur = view != null ? view.getUrl() : null;
                    if (cur != null && !"about:blank".equals(cur)) {
                        statusText.setText("正在加载 Antigravity (" + newProgress + "%)...");
                    }
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    String m = consoleMessage.message();
                    appendError("JS: " + m);
                    if (m != null && m.contains("Missing LS CSRF token cookie")) {
                        runOnUiThread(MainActivity.this::handleMissingCsrfToken);
                    }
                }
                return super.onConsoleMessage(consoleMessage);
            }

            @Override
            public boolean onShowFileChooser(
                    WebView webView,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback.onReceiveValue(null);
                }
                MainActivity.this.filePathCallback = filePathCallback;
                try {
                    startActivityForResult(fileChooserParams.createIntent(), FILE_CHOOSER_REQUEST_CODE);
                } catch (Exception e) {
                    MainActivity.this.filePathCallback = null;
                    Toast.makeText(MainActivity.this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
            scheduleRootCheck(0);
        } else {
            startAutoFlow();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activeInstance = this;
        if (waitingForOAuthReturn && !appRendered) {
            waitingForOAuthReturn = false;
            if ("CALLBACK".equals(pendingAuthMode)) {
                // Prevent auto-reopening browser if user cancelled sign-in early;
                // use verify_login so we wait up to 5s for background `agy login` to exit after token exchange
                allowAutoOpenOAuthBrowser = false;
                requestTermuxAutoLogin("verify_login", "已从浏览器返回，正在等待 Google 完成令牌交换...\n（约 5～10 秒；若未登录可直接点下方返回）");
                cancelWaitBtn.setVisibility(View.VISIBLE);
            }
        }
    }

    @Override
    protected void onDestroy() {
        cancelCallbackTimeout();
        if (activeInstance == this) {
            activeInstance = null;
        }
        super.onDestroy();
    }

    private Button makeStyledButton(String text, String bgHex, String textHex, float density) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(14);
        btn.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(10 * density);
        btn.setBackground(bg);
        int hPad = (int) (14 * density);
        int vPad = (int) (12 * density);
        btn.setPadding(hPad, vPad, hPad, vPad);
        return btn;
    }

    private boolean isPort4400Open() {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", 4400), 400);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isTermuxInstalled() {
        try {
            getPackageManager().getPackageInfo(TERMUX_PKG, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void startAutoFlow() {
        autoTokenAttempted = false;
        autoRestartAttempted = false;
        allowAutoOpenOAuthBrowser = true;
        showLoadingState("正在检查本地服务 (4400)...");
        new Thread(() -> {
            if (isPort4400Open()) {
                runOnUiThread(() -> reloadApp(PRIMARY_URL));
            } else {
                runOnUiThread(() -> requestTermuxAutoLogin("auto", "正在检查登录状态并自动启动 agy --hub..."));
            }
        }).start();
    }

    private void handleMissingCsrfToken() {
        if (appRendered) return;
        if (!autoTokenAttempted) {
            autoTokenAttempted = true;
            requestTermuxAutoLogin("auto", "检测到需要认证，正在自动拉取 Token...");
        } else if (!autoRestartAttempted) {
            autoRestartAttempted = true;
            requestTermuxAutoLogin("restart", "旧 Token 已失效，正在自动重启 agy --hub 获取新 Token...");
        } else {
            showControlPanel(
                    "自动获取 Token 未成功\n点「一键启动并自动登录」重试，或检查 Termux 配置",
                    true,
                    false);
        }
    }

    private void requestTermuxAutoLogin(String mode, String message) {
        pendingMode = mode;
        if (!isTermuxInstalled()) {
            showControlPanel("未检测到 Termux，请先安装 Termux 并部署 agy CLI", false, false);
            return;
        }
        if (checkSelfPermission(TERMUX_PERM) != PackageManager.PERMISSION_GRANTED) {
            showLoadingState("需要授权调用 Termux，请在弹窗中允许...");
            requestPermissions(new String[]{TERMUX_PERM}, TERMUX_PERM_REQUEST_CODE);
            return;
        }
        showLoadingState(message);
        dispatchTermuxScript(AUTO_LOGIN_BASH_SCRIPT, mode);
    }

    private void submitOAuthCodeToTermux(String authCode) {
        if (checkSelfPermission(TERMUX_PERM) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{TERMUX_PERM}, TERMUX_PERM_REQUEST_CODE);
            return;
        }
        showLoadingState("正在提交验证码完成 Google 登录...");
        dispatchTermuxScript(SUBMIT_AUTH_CODE_BASH_SCRIPT, authCode);
    }

    private void dispatchTermuxScript(String script, String arg1) {
        cancelCallbackTimeout();
        final int reqId = ++requestSeq;
        pendingRequestId = reqId;

        try {
            Intent callbackIntent = new Intent(this, TermuxResultReceiver.class);
            callbackIntent.setAction(TermuxResultReceiver.ACTION_TERMUX_RESULT);
            callbackIntent.setPackage(getPackageName());
            callbackIntent.putExtra(TermuxResultReceiver.EXTRA_REQUEST_ID, reqId);

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                piFlags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    this, reqId, callbackIntent, piFlags);

            Intent intent = new Intent("com.termux.RUN_COMMAND");
            intent.setComponent(new ComponentName(TERMUX_PKG, "com.termux.app.RunCommandService"));
            intent.putExtra("com.termux.RUN_COMMAND_PATH", TERMUX_BASH);
            intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS",
                    new String[]{"-c", script, "--", arg1});
            intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", TERMUX_HOME);
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
            intent.putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pendingIntent);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }

            callbackTimeoutRunnable = () -> {
                if (pendingRequestId != reqId || appRendered) return;
                pendingRequestId = -1;
                new Thread(() -> {
                    boolean open = isPort4400Open();
                    runOnUiThread(() -> {
                        if (open && !autoTokenAttempted) {
                            reloadApp(PRIMARY_URL);
                        } else {
                            copyCmdPayload = SETUP_ALLOW_EXTERNAL_CMD;
                            copyCmdBtn.setText("📋 复制 Termux 权限命令");
                            showControlPanel(
                                    "等待 Termux 回调超时\n请确认 Termux 已开启 allow-external-apps = true 并允许后台运行",
                                    true,
                                    false);
                        }
                    });
                }).start();
            };
            handler.postDelayed(callbackTimeoutRunnable, TERMUX_CALLBACK_TIMEOUT_MS);
        } catch (Exception e) {
            appendError("拉起 Termux 失败: " + e.getMessage());
            showControlPanel("调用 Termux 失败，请检查 Termux 权限设置", true, false);
        }
    }

    private void cancelCallbackTimeout() {
        if (callbackTimeoutRunnable != null) {
            handler.removeCallbacks(callbackTimeoutRunnable);
            callbackTimeoutRunnable = null;
        }
    }

    private void onTermuxResult(int requestId, String stdout, String stderr, int exitCode, String errmsg) {
        if (requestId != pendingRequestId) return;
        pendingRequestId = -1;
        cancelCallbackTimeout();

        String tokenUrl = null;
        String authUrl = null;
        String authMode = "CALLBACK";
        String status = null;
        String errCode = null;
        StringBuilder extraLog = new StringBuilder();

        if (stdout != null) {
            String[] lines = stdout.split("\\r?\\n");
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("TOKEN_URL=")) {
                    tokenUrl = line.substring("TOKEN_URL=".length()).trim();
                } else if (line.startsWith("AUTH_URL=")) {
                    authUrl = line.substring("AUTH_URL=".length()).trim();
                } else if (line.startsWith("AUTH_MODE=")) {
                    authMode = line.substring("AUTH_MODE=".length()).trim();
                } else if (line.startsWith("STATUS=")) {
                    status = line.substring("STATUS=".length()).trim();
                } else if (line.startsWith("ERR=")) {
                    errCode = line.substring("ERR=".length()).trim();
                } else {
                    extraLog.append(line).append("\n");
                }
            }
        }

        if (tokenUrl != null && !tokenUrl.isEmpty()) {
            reloadApp(tokenUrl);
            return;
        }

        if ("LOGIN_OK".equals(status)) {
            authCodeInput.setText("");
            Toast.makeText(this, "Google 登录成功！正在启动 agy --hub...", Toast.LENGTH_SHORT).show();
            autoTokenAttempted = false;
            autoRestartAttempted = false;
            requestTermuxAutoLogin("auto", "Google 登录成功！正在启动 agy --hub 并获取 Token...");
            return;
        }

        if (authUrl != null && !authUrl.isEmpty()) {
            pendingAuthUrl = authUrl;
            pendingAuthMode = authMode;
            String prompt = "CALLBACK".equals(authMode)
                    ? "请先在浏览器完成 Google 账号登录\n授权后关掉网页即可自动进入全屏（若页面给了验证码，也可直接在下方粘贴提交）"
                    : "请在浏览器完成 Google 登录并复制验证码\n关掉网页回到这里，直接粘贴进下方原生输入框提交（无需进 Termux）";
            showControlPanel(prompt, false, true);
            if (allowAutoOpenOAuthBrowser) {
                allowAutoOpenOAuthBrowser = false;
                waitingForOAuthReturn = true;
                openInChromeCustomTab(authUrl);
            }
            return;
        }

        if ("RUNNING_NO_LOG".equals(status)) {
            if (autoTokenAttempted && !autoRestartAttempted) {
                autoRestartAttempted = true;
                requestTermuxAutoLogin("restart", "检测到手动启动的 agy --hub，正在接管重启并获取 Token...");
            } else {
                reloadApp(PRIMARY_URL);
            }
            return;
        }

        if ("RUNNING_NO_TOKEN".equals(status)) {
            reloadApp(PRIMARY_URL);
            return;
        }

        if ("AGY_NOT_FOUND".equals(errCode)) {
            copyCmdPayload = INSTALL_AGY_CMD;
            copyCmdBtn.setText("📋 复制 agy 安装命令");
            showControlPanel(
                    "Termux 中未检测到 agy CLI\n点击下方复制安装命令，在 Termux 粘贴执行后再回来点「一键登录」",
                    true,
                    false);
            return;
        }

        if ("NO_AUTH_SESSION".equals(errCode) || "LOGIN_VERIFY_FAILED".equals(errCode)) {
            if (extraLog.length() > 0) {
                appendError(extraLog.toString().trim());
            }
            showControlPanel(
                    "验证码未通过或登录会话已过期\n请点「网页登录 / 切换 Google 账号」重新打开登录页再试",
                    false,
                    true);
            return;
        }

        if (errmsg != null && !errmsg.isEmpty()) {
            appendError("Termux: " + errmsg);
        }
        if (stderr != null && !stderr.trim().isEmpty()) {
            appendError(stderr.trim());
        }
        if (extraLog.length() > 0) {
            appendError(extraLog.toString().trim());
        }
        if (errorLog.length() == 0) {
            appendError("exitCode=" + exitCode);
        }

        copyCmdPayload = SETUP_ALLOW_EXTERNAL_CMD;
        copyCmdBtn.setText("📋 复制 Termux 权限命令");
        showControlPanel(
                "自动启动未拿到登录链接\n可点「一键启动并自动登录」重试，或确认 Termux 配置",
                true,
                false);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == TERMUX_PERM_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                showLoadingState("已获授权，正在后台检查登录并启动 agy --hub...");
                dispatchTermuxScript(AUTO_LOGIN_BASH_SCRIPT, pendingMode);
            } else {
                showControlPanel("未授予 Termux 命令权限\n请在系统应用权限中允许调用 Termux 后重试", false, false);
            }
        }
    }

    private void copyToClipboard(String text, String toastMsg) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("termux_cmd", text));
            Toast.makeText(this, toastMsg, Toast.LENGTH_LONG).show();
        }
    }

    private void openTermuxApp() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(TERMUX_PKG);
        if (launch != null) {
            startActivity(launch);
        } else {
            Toast.makeText(this, "未找到 Termux 应用", Toast.LENGTH_SHORT).show();
        }
    }

    private void openInChromeCustomTab(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        Bundle extras = new Bundle();
        extras.putBinder("android.support.customtabs.extra.SESSION", null);
        intent.putExtras(extras);
        int darkColor = Color.parseColor("#121212");
        intent.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", darkColor);
        intent.putExtra("android.support.customtabs.extra.NAVIGATION_BAR_COLOR", darkColor);
        intent.putExtra("android.support.customtabs.extra.ENABLE_URLBAR_HIDING", true);
        intent.putExtra("androidx.browser.customtabs.extra.COLOR_SCHEME", 2);
        intent.setPackage("com.android.chrome");
        try {
            startActivity(intent);
        } catch (Exception e) {
            intent.setPackage(null);
            try {
                startActivity(intent);
            } catch (Exception ignored) {
                Toast.makeText(this, "未找到可用的浏览器", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void scheduleRootCheck(int attempt) {
        if (appRendered) return;
        handler.postDelayed(() -> {
            if (appRendered || webView == null) return;
            webView.evaluateJavascript(
                    "(function(){var r=document.getElementById('root'); return r && r.children && r.children.length > 0 ? '1' : '0';})()",
                    value -> {
                        if ("\"1\"".equals(value)) {
                            appRendered = true;
                            CookieManager.getInstance().flush();
                            overlayScroll.setVisibility(View.GONE);
                        } else if (attempt < 20) {
                            scheduleRootCheck(attempt + 1);
                        } else if (oneClickLoginBtn.getVisibility() != View.VISIBLE
                                && oauthSection.getVisibility() != View.VISIBLE) {
                            handleMissingCsrfToken();
                        }
                    });
        }, 400);
    }

    private void appendError(String msg) {
        if (msg != null && errorLog.length() < 1200) {
            errorLog.append(msg).append("\n");
        }
    }

    private void showLoadingState(String message) {
        appRendered = false;
        spinner.setVisibility(View.VISIBLE);
        statusText.setText(message);
        debugText.setVisibility(View.GONE);
        cancelWaitBtn.setVisibility(View.GONE);
        oauthSection.setVisibility(View.GONE);
        oneClickLoginBtn.setVisibility(View.GONE);
        googleLoginTriggerBtn.setVisibility(View.GONE);
        helperRow.setVisibility(View.GONE);
        urlInput.setVisibility(View.GONE);
        manualRow.setVisibility(View.GONE);
        overlayScroll.setVisibility(View.VISIBLE);
    }

    private void showControlPanel(String title, boolean showHelperRow, boolean showOAuthSection) {
        spinner.setVisibility(View.GONE);
        cancelWaitBtn.setVisibility(View.GONE);
        statusText.setText(title);
        if (errorLog.length() > 0) {
            debugText.setText(errorLog.toString().trim());
            debugText.setVisibility(View.VISIBLE);
        } else {
            debugText.setVisibility(View.GONE);
        }
        oauthSection.setVisibility(showOAuthSection ? View.VISIBLE : View.GONE);
        oneClickLoginBtn.setVisibility(View.VISIBLE);
        googleLoginTriggerBtn.setVisibility(View.VISIBLE);
        helperRow.setVisibility(showHelperRow ? View.VISIBLE : View.GONE);
        urlInput.setVisibility(View.VISIBLE);
        manualRow.setVisibility(View.VISIBLE);
        overlayScroll.setVisibility(View.VISIBLE);
    }

    private void reloadApp(String url) {
        appRendered = false;
        triedFallback = false;
        errorLog.setLength(0);
        String displayUrl = url;
        if (displayUrl != null && displayUrl.contains("#t=")) {
            displayUrl = displayUrl.substring(0, displayUrl.indexOf("#t=")) + "#t=***";
        }
        showLoadingState("正在加载 " + displayUrl + " ...");
        // Force a full reload even when only the #t=... hash fragment changed
        if (url != null && url.contains("#")) {
            webView.loadUrl("about:blank");
            handler.postDelayed(() -> webView.loadUrl(url), 120);
        } else {
            webView.loadUrl(url);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            if (filePathCallback != null) {
                Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (webView != null && webView.canGoBack()) {
                webView.goBack();
                return true;
            }
            long now = System.currentTimeMillis();
            if (now - lastBackPressTime < 2000) {
                finish();
            } else {
                lastBackPressTime = now;
                Toast.makeText(this, "再按一次返回退出", Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
