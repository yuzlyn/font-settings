package io.github.yuzlyn.fontsettings;

import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Implements the {@code window.ksu.exec(command, optionsJson, callbackName)}
 * contract used by the module WebUI. The call returns immediately and the
 * result is delivered by invoking the JS callback with (errno, stdout, stderr).
 */
public final class RootBridge {
    private final WebView webView;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private volatile boolean closed;

    public RootBridge(WebView webView) {
        this.webView = webView;
    }

    @JavascriptInterface
    public String exec(String command, String options, String callbackName) {
        if (command == null || command.isEmpty()) {
            return null;
        }
        long timeout = 30000L;
        if (options != null && !options.isEmpty()) {
            try {
                timeout = new JSONObject(options).optLong("timeout", timeout);
            } catch (Exception ignored) {
                // Keep the default when the host passes a non-JSON string.
            }
        }
        final long effectiveTimeout = Math.max(1000L, Math.min(timeout, 600000L));
        final String callback = callbackName == null ? "" : callbackName;

        pool.execute(() -> {
            RootShell.Result result = RootShell.run(command, effectiveTimeout);
            String script = "if(window[" + JSONObject.quote(callback) + "])window["
                    + JSONObject.quote(callback) + "](" + result.code + ","
                    + JSONObject.quote(result.output) + ",\"\");";
            main.post(() -> {
                if (!closed && webView != null) {
                    webView.evaluateJavascript(script, null);
                }
            });
        });
        return null;
    }

    public void shutdown() {
        closed = true;
        pool.shutdownNow();
    }
}
