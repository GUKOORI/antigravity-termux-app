package com.local.antigravity;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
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
import android.widget.TextView;
import android.widget.Toast;

import java.net.InetSocketAddress;
import java.net.Socket;

public class MainActivity extends Activity {
    private static final String PRIMARY_URL = "http://localhost:4400";
    private static final String FALLBACK_URL = "http://127.0.0.1:4400";
    private static final String TERMUX_PERM = "com.termux.permission.RUN_COMMAND";
    private static final String START_SCRIPT = "/data/data/com.termux/files/home/.termux/start-agy-hub.sh";
    private static final String TERMUX_WORKDIR = "/data/data/com.termux/files/home/work";
    private static final int FILE_CHOOSER_REQUEST_CODE = 1001;
    private static final int TERMUX_PERM_REQUEST_CODE = 1002;

    private WebView webView;
    private LinearLayout loadingOverlay;
    private ProgressBar spinner;
    private TextView statusText;
    private TextView debugText;
    private EditText urlInput;
    private LinearLayout buttonRow;
    private Button chromeFallbackBtn;
    private ValueCallback<Uri[]> filePathCallback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StringBuilder errorLog = new StringBuilder();
    private long lastBackPressTime = 0;
    private boolean triedFallback = false;
    private boolean appRendered = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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

        // Overlay for loading, auto-starting Termux, and auth fallback
        loadingOverlay = new LinearLayout(this);
        loadingOverlay.setOrientation(LinearLayout.VERTICAL);
        loadingOverlay.setGravity(Gravity.CENTER);
        loadingOverlay.setBackgroundColor(Color.parseColor("#121212"));
        int pad = (int) (24 * d);
        loadingOverlay.setPadding(pad, pad, pad, pad);

        spinner = new ProgressBar(this);
        loadingOverlay.addView(spinner);

        statusText = new TextView(this);
        statusText.setText("正在检查本地服务 (localhost:4400)...");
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

        urlInput = new EditText(this);
        urlInput.setHint("粘贴 4400 端口完整启动链接（首次认证用）");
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
        inParams.topMargin = (int) (16 * d);
        loadingOverlay.addView(urlInput, inParams);

        buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER);
        buttonRow.setVisibility(View.GONE);

        Button openUrlBtn = new Button(this);
        openUrlBtn.setText("打开链接");
        openUrlBtn.setOnClickListener(v -> {
            String customUrl = urlInput.getText().toString().trim();
            if (customUrl.isEmpty()) {
                checkAndStartServiceThenLoad(PRIMARY_URL);
            } else {
                if (!customUrl.startsWith("http://") && !customUrl.startsWith("https://")) {
                    customUrl = "http://" + customUrl;
                }
                reloadApp(customUrl);
            }
        });
        buttonRow.addView(openUrlBtn);

        Button retryBtn = new Button(this);
        retryBtn.setText("重试 / 拉起服务");
        retryBtn.setOnClickListener(v -> checkAndStartServiceThenLoad(PRIMARY_URL));
        LinearLayout.LayoutParams rbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rbParams.leftMargin = (int) (10 * d);
        buttonRow.addView(retryBtn, rbParams);

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = (int) (14 * d);
        loadingOverlay.addView(buttonRow, rowParams);

        chromeFallbackBtn = new Button(this);
        chromeFallbackBtn.setText("临时用 Chrome 轻窗口打开");
        chromeFallbackBtn.setVisibility(View.GONE);
        chromeFallbackBtn.setOnClickListener(v -> openInChromeCustomTab(PRIMARY_URL));
        LinearLayout.LayoutParams cfParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cfParams.topMargin = (int) (8 * d);
        loadingOverlay.addView(chromeFallbackBtn, cfParams);

        root.addView(loadingOverlay, new FrameLayout.LayoutParams(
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
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if ("about:blank".equals(url)) return;
                CookieManager.getInstance().flush();
                if (!appRendered && buttonRow.getVisibility() != View.VISIBLE) {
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
                        showErrorState("无法连接到本地端口 4400\n点「重试 / 拉起服务」自动启动 Termux");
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
                if (!appRendered) {
                    statusText.setText("正在加载 Antigravity (" + newProgress + "%)...");
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    String m = consoleMessage.message();
                    appendError("JS: " + m);
                    if (m != null && m.contains("Missing LS CSRF token cookie")) {
                        runOnUiThread(() -> showErrorState(
                                "需要首次认证 Cookie\n请粘贴 4400 端口完整启动链接打开一次（或点下方用 Chrome 打开）"));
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
            checkAndStartServiceThenLoad(PRIMARY_URL);
        }
    }

    private boolean isPort4400Open() {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", 4400), 400);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void checkAndStartServiceThenLoad(String targetUrl) {
        appRendered = false;
        triedFallback = false;
        errorLog.setLength(0);
        spinner.setVisibility(View.VISIBLE);
        debugText.setVisibility(View.GONE);
        urlInput.setVisibility(View.GONE);
        buttonRow.setVisibility(View.GONE);
        chromeFallbackBtn.setVisibility(View.GONE);
        statusText.setText("正在检查本地服务 (4400)...");
        loadingOverlay.setVisibility(View.VISIBLE);

        new Thread(() -> {
            if (isPort4400Open()) {
                runOnUiThread(() -> reloadApp(targetUrl));
            } else {
                runOnUiThread(() -> requestTermuxStartAndWait(targetUrl));
            }
        }).start();
    }

    private void requestTermuxStartAndWait(String targetUrl) {
        if (checkSelfPermission(TERMUX_PERM) != PackageManager.PERMISSION_GRANTED) {
            statusText.setText("需要授权调用 Termux 自动启动 agy --hub...");
            requestPermissions(new String[]{TERMUX_PERM}, TERMUX_PERM_REQUEST_CODE);
            return;
        }
        triggerTermuxRunCommand();
        waitForPortAndLoad(targetUrl, 0);
    }

    private void triggerTermuxRunCommand() {
        statusText.setText("正在后台拉起 Termux agy --hub...");
        try {
            Intent intent = new Intent("com.termux.RUN_COMMAND");
            intent.setComponent(new ComponentName("com.termux", "com.termux.app.RunCommandService"));
            intent.putExtra("com.termux.RUN_COMMAND_PATH", START_SCRIPT);
            intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", TERMUX_WORKDIR);
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            appendError("拉起 Termux 失败: " + e.getMessage());
        }
    }

    private void waitForPortAndLoad(String targetUrl, int attempt) {
        new Thread(() -> {
            if (isPort4400Open()) {
                runOnUiThread(() -> reloadApp(targetUrl));
            } else if (attempt < 30) {
                runOnUiThread(() -> statusText.setText(
                        "正在等待 agy --hub 启动... (" + ((attempt + 1) / 2) + "s)"));
                handler.postDelayed(() -> waitForPortAndLoad(targetUrl, attempt + 1), 500);
            } else {
                runOnUiThread(() -> showErrorState(
                        "自动拉起超时，请确认 Termux 已允许后台运行并授权 RUN_COMMAND"));
            }
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == TERMUX_PERM_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                triggerTermuxRunCommand();
                waitForPortAndLoad(PRIMARY_URL, 0);
            } else {
                showErrorState("未授予 Termux 命令权限，请先手动在 Termux 启动 agy --hub");
            }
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
                            loadingOverlay.setVisibility(View.GONE);
                        } else if (attempt < 20) {
                            scheduleRootCheck(attempt + 1);
                        } else if (buttonRow.getVisibility() != View.VISIBLE) {
                            showErrorState("界面渲染超时（#root 为空）\n首次打开请粘贴 4400 端口完整启动链接");
                        }
                    });
        }, 400);
    }

    private void appendError(String msg) {
        if (errorLog.length() < 1200) {
            errorLog.append(msg).append("\n");
        }
    }

    private void showErrorState(String title) {
        spinner.setVisibility(View.GONE);
        statusText.setText(title);
        if (errorLog.length() > 0) {
            debugText.setText(errorLog.toString().trim());
            debugText.setVisibility(View.VISIBLE);
        }
        urlInput.setVisibility(View.VISIBLE);
        buttonRow.setVisibility(View.VISIBLE);
        chromeFallbackBtn.setVisibility(View.VISIBLE);
        loadingOverlay.setVisibility(View.VISIBLE);
    }

    private void reloadApp(String url) {
        appRendered = false;
        triedFallback = false;
        errorLog.setLength(0);
        spinner.setVisibility(View.VISIBLE);
        debugText.setVisibility(View.GONE);
        urlInput.setVisibility(View.GONE);
        buttonRow.setVisibility(View.GONE);
        chromeFallbackBtn.setVisibility(View.GONE);
        statusText.setText("正在加载 " + url + " ...");
        loadingOverlay.setVisibility(View.VISIBLE);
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
