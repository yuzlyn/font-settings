package io.github.yuzlyn.fontsettings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.DisplayCutout;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Front-end host for the font-settings KernelSU module.
 *
 * The module keeps doing the actual systemless font mounting; this activity
 * only reproduces what the KernelSU manager's WebUI host provides:
 * a root shell bridge, a file picker and a full-screen WebView. The UI itself
 * is loaded from the installed module, so it always matches the module version.
 */
public final class MainActivity extends Activity {
    private static final int REQUEST_FILE = 1001;
    private static final String LOCAL_UI_URL = "http://127.0.0.1:7125";

    private static final String[] MODULE_DIRS = {
            "/data/adb/modules_update/font-settings",
            "/data/adb/modules/font-settings",
            "/data/adb/modules_update/font_setting_coloros16",
            "/data/adb/modules/font_setting_coloros16",
    };

    private FrameLayout root;
    private WebView webView;
    private LinearLayout loading;
    private TextView loadingLabel;
    private RootBridge bridge;
    private ValueCallback<Uri[]> fileCallback;
    private boolean usingLocalService;
    private boolean serviceFallbackTried;
    private int insetTopPx;
    private int insetBottomPx;
    private int insetLeftPx;
    private int insetRightPx;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildLayout();
        configureWebView();
        applySystemBars();
        applyWindowInsets();
        startBootstrap();
    }

    private void buildLayout() {
        root = new FrameLayout(this);
        webView = new WebView(this);
        webView.setVisibility(View.INVISIBLE);
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        loading = new LinearLayout(this);
        loading.setOrientation(LinearLayout.VERTICAL);
        loading.setGravity(android.view.Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(this);
        loading.addView(spinner);
        loadingLabel = new TextView(this);
        loadingLabel.setTextColor(0xFF9AA0A6);
        loadingLabel.setTextSize(14f);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = (int) (16 * getResources().getDisplayMetrics().density);
        loading.addView(loadingLabel, labelParams);
        root.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER));

        setContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        // Honour <meta name="viewport" content="width=device-width">. Without
        // this the WebView falls back to a desktop-width layout and scales the
        // whole page down, which looks like a broken zoom level.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        // Purely CSS-driven UI: keep one CSS pixel = one dp, and ignore the
        // system font scale so the preview and the chrome keep their metrics.
        settings.setTextZoom(100);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        if (Build.VERSION.SDK_INT >= 33) {
            settings.setAlgorithmicDarkeningAllowed(false);
        } else if (Build.VERSION.SDK_INT >= 29) {
            settings.setForceDark(WebSettings.FORCE_DARK_OFF);
        }
        webView.setBackgroundColor(Color.TRANSPARENT);
        WebView.setWebContentsDebuggingEnabled(false);

        bridge = new RootBridge(webView);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                view.setVisibility(View.VISIBLE);
                loading.setVisibility(View.GONE);
                // Insets and the font scale captured before the navigation
                // belong to the previous document; re-apply both.
                pushInsets();
                pushFontScale();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                // The loopback server died between the probe and the load; fall
                // back to the bundled copy instead of showing a blank page.
                if (request.isForMainFrame() && usingLocalService && !serviceFallbackTried) {
                    serviceFallbackTried = true;
                    usingLocalService = false;
                    startBootstrap();
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("file".equals(uri.getScheme())) {
                    return false;
                }
                if (usingLocalService && uri.getHost() != null
                        && ("127.0.0.1".equals(uri.getHost()) || "localhost".equals(uri.getHost()))) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException ignored) {
                    // No browser/activity for this link; keep the WebUI usable.
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), REQUEST_FILE);
                    return true;
                } catch (ActivityNotFoundException error) {
                    fileCallback = null;
                    return false;
                }
            }
        });
    }

    private void applySystemBars() {
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int background = night ? 0xFF141317 : 0xFFFEF7FF;
        getWindow().setBackgroundDrawable(new ColorDrawable(background));
        root.setBackgroundColor(background);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        // Uses the pre-API-30 flags on purpose: referencing Insets /
        // WindowInsetsController classes on API 26-29 can fail class
        // verification even when the code path is guarded.
        int flags = 0;
        if (!night) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void applyWindowInsets() {
        if (Build.VERSION.SDK_INT < 30) {
            // The platform already fits the content below the system bars.
            return;
        }
        // Draw behind the bars and let the WebUI own the spacing, so the page
        // background reaches the screen edges instead of leaving a dark band
        // above the app bar and under the gesture pill.
        getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            // Stable insets: the keyboard opening must not push the bottom
            // navigation up, it only shrinks the sheet above the IME.
            DisplayCutout cutout = insets.getDisplayCutout();
            insetTopPx = Math.max(insets.getStableInsetTop(), safeInset(cutout, 0));
            insetBottomPx = Math.max(insets.getStableInsetBottom(), safeInset(cutout, 3));
            insetLeftPx = Math.max(insets.getStableInsetLeft(), safeInset(cutout, 1));
            insetRightPx = Math.max(insets.getStableInsetRight(), safeInset(cutout, 2));
            pushInsets();
            return insets;
        });
    }

    /**
     * The system font-size setting, handed to the page as a number. The WebUI
     * multiplies text by it, icons and spacing by a gentler curve, so a larger
     * system font grows the reading size without inflating every container.
     * textZoom stays at 100 so the two mechanisms never stack.
     */
    private void pushFontScale() {
        if (webView == null) {
            return;
        }
        float scale = getResources().getConfiguration().fontScale;
        if (scale < 0.85f) {
            scale = 0.85f;
        } else if (scale > 1.3f) {
            scale = 1.3f;
        }
        // Trim trailing zeros so the JS literal stays tidy (1.15, not 1.1500001).
        String value = String.format(java.util.Locale.US, "%.3f", scale)
                .replaceAll("0+$", "").replaceAll("\\.$", "");
        webView.evaluateJavascript(
                "(function(){document.documentElement.style.setProperty('--font-scale','"
                        + value + "');})()", null);
    }

    /** Reads one side of the display cutout: 0 top, 1 left, 2 right, 3 bottom. */
    private static int safeInset(DisplayCutout cutout, int side) {
        if (cutout == null) {
            return 0;
        }
        switch (side) {
            case 0: return cutout.getSafeInsetTop();
            case 1: return cutout.getSafeInsetLeft();
            case 2: return cutout.getSafeInsetRight();
            default: return cutout.getSafeInsetBottom();
        }
    }

    /** Hands the bar insets to the page as CSS pixels; the page owns layout. */
    private void pushInsets() {
        if (webView == null) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        if (density <= 0f) {
            density = 1f;
        }
        String js = "(function(){var s=document.documentElement.style;"
                + "s.setProperty('--inset-top','" + (insetTopPx / density) + "px');"
                + "s.setProperty('--inset-bottom','" + (insetBottomPx / density) + "px');"
                + "s.setProperty('--inset-left','" + (insetLeftPx / density) + "px');"
                + "s.setProperty('--inset-right','" + (insetRightPx / density) + "px');})()";
        webView.evaluateJavascript(js, null);
    }

    private void startBootstrap() {
        setLoading(getString(R.string.loading_module));
        new Thread(() -> {
            if (localServiceReady()) {
                loadLocalService();
                return;
            }
            if (!serviceFallbackTried) {
                serviceFallbackTried = true;
                setLoading(getString(R.string.loading_root));
            }
            bootstrap();
        }, "font-settings-bootstrap").start();
    }

    /**
     * The module already runs its own WebUI server on loopback and that
     * server's CGI endpoint executes as root, so this app does not need a su
     * grant of its own. Loading the same URL a browser would use also removes
     * any chance of the WebView picking a different zoom level than expected.
     */
    private boolean localServiceReady() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(LOCAL_UI_URL + "/index.html").openConnection();
            connection.setConnectTimeout(700);
            connection.setReadTimeout(1500);
            connection.setInstanceFollowRedirects(false);
            if (connection.getResponseCode() != 200) {
                return false;
            }
            try (InputStream stream = connection.getInputStream()) {
                byte[] probe = new byte[64];
                return stream.read(probe) > 0;
            }
        } catch (Exception ignored) {
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void loadLocalService() {
        runOnUiThread(() -> {
            if (!isAlive()) return;
            usingLocalService = true;
            // app.js prefers window.ksu over the HTTP transport. Leaving the
            // interface out lets it auto-detect the local service instead.
            webView.removeJavascriptInterface("ksu");
            loading.setVisibility(View.GONE);
            webView.loadUrl(LOCAL_UI_URL + "/index.html");
        });
    }

    private void bootstrap() {
        RootShell.Result identity = RootShell.run("id", 120000L);
        if (!identity.output.contains("uid=0")) {
            showFatal(getString(R.string.root_denied_title),
                    getString(R.string.root_denied_message), this::startBootstrap);
            return;
        }

        setLoading(getString(R.string.loading_module));
        String moduleDir = findModuleDir();
        if (moduleDir == null) {
            showFatal(getString(R.string.module_missing_title),
                    getString(R.string.module_missing_message), this::startBootstrap);
            return;
        }

        RootShell.Result state = RootShell.run(
                "if [ -f " + quote(moduleDir + "/disable") + " ] || [ -f " + quote(moduleDir + "/remove")
                        + " ]; then echo disabled; fi", 10000L);
        if (state.output.contains("disabled")) {
            showWarning(getString(R.string.module_disabled_title),
                    getString(R.string.module_disabled_message), () -> copyAndLoad(moduleDir));
            return;
        }
        copyAndLoad(moduleDir);
    }

    private void copyAndLoad(String moduleDir) {
        File webroot = new File(getCacheDir(), "webroot");
        String uid = String.valueOf(android.os.Process.myUid());
        String destination = quote(webroot.getAbsolutePath());
        String command = "rm -rf " + destination
                + " && cp -r " + quote(moduleDir + "/webroot") + " " + destination
                + " && chown -R " + uid + ":" + uid + " " + destination
                + " && chmod -R u+rwX " + destination
                + " && (restorecon -R " + destination + " 2>/dev/null"
                + " || chcon -R u:object_r:app_data_file:s0 " + destination + " 2>/dev/null || true)";
        RootShell.Result copied = RootShell.run(command, 60000L);
        File index = new File(webroot, "index.html");
        if (copied.code != 0 || !index.isFile()) {
            showFatal(getString(R.string.webui_failed_title),
                    trim(copied.output, 500), this::startBootstrap);
            return;
        }

        runOnUiThread(() -> {
            if (!isAlive()) return;
            usingLocalService = false;
            webView.addJavascriptInterface(bridge, "ksu");
            loading.setVisibility(View.GONE);
            webView.loadUrl("file://" + index.getAbsolutePath());
        });
    }

    private String findModuleDir() {
        for (String candidate : MODULE_DIRS) {
            RootShell.Result result = RootShell.run(
                    "test -f " + quote(candidate + "/webroot/index.html") + " && echo ok", 10000L);
            if (result.code == 0 && result.output.trim().equals("ok")) {
                return candidate;
            }
        }
        return null;
    }

    private static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static String trim(String value, int limit) {
        if (value == null) {
            return "";
        }
        String text = value.trim();
        return text.length() <= limit ? text : text.substring(0, limit) + "…";
    }

    private boolean isAlive() {
        return !isFinishing() && !isDestroyed();
    }

    private void setLoading(String message) {
        runOnUiThread(() -> {
            if (!isAlive()) return;
            loading.setVisibility(View.VISIBLE);
            webView.setVisibility(View.INVISIBLE);
            loadingLabel.setText(message);
        });
    }

    private void showFatal(String title, String message, Runnable retry) {
        runOnUiThread(() -> {
            if (!isAlive()) return;
            new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(R.string.retry, (dialog, which) -> retry.run())
                .setNegativeButton(R.string.quit, (dialog, which) -> finish())
                .show();
        });
    }

    private void showWarning(String title, String message, Runnable proceed) {
        runOnUiThread(() -> {
            if (!isAlive()) return;
            new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(R.string.open_anyway, (dialog, which) ->
                        new Thread(proceed, "font-settings-continue").start())
                .setNegativeButton(R.string.quit, (dialog, which) -> finish())
                .show();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FILE) {
            return;
        }
        Uri[] result = null;
        if (resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                ClipData clip = data.getClipData();
                result = new Uri[clip.getItemCount()];
                for (int index = 0; index < clip.getItemCount(); index += 1) {
                    result[index] = clip.getItemAt(index).getUri();
                }
            } else if (data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
        }
        if (fileCallback != null) {
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView == null) {
            super.onBackPressed();
            return;
        }
        // Let the WebUI handle its own screen stack; only exit when it has
        // nothing to go back to.
        webView.evaluateJavascript(
                "(function(){var b=document.querySelector('#back-button, [data-back]');"
                        + "if(b&&b.offsetParent!==null){b.click();return 'handled';}return 'exit';})()",
                value -> {
                    if (value == null || value.contains("exit")) {
                        finish();
                    }
                });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            // Drives document.visibilitychange, which the WebUI uses to detect
            // that the system file picker actually opened.
            webView.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applySystemBars();
        applyWindowInsets();
        pushFontScale();
    }

    @Override
    protected void onDestroy() {
        if (bridge != null) {
            bridge.shutdown();
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
