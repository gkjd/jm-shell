package app.jmweb;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.app.Activity;

/**
 * JM 本地浏览器的外壳。
 *
 * 它自己不抓数据：所有接口和封面都由本机 127.0.0.1:8080 上的 jm-web 服务提供，
 * 这个 Activity 只负责全屏显示那个页面，并在服务没起来时给出提示。
 */
public class MainActivity extends Activity {

    private static final String START_URL = "http://127.0.0.1:8080/";
    private static final int AUTO_RETRY = 5;
    private static final long RETRY_DELAY_MS = 3000L;

    private WebView web;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int retriesLeft = AUTO_RETRY;
    private boolean offlineShown = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        web.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        WebView.setWebContentsDebuggingEnabled(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String host = u.getHost() == null ? "" : u.getHost();
                if (host.equals("127.0.0.1") || host.equals("localhost")) {
                    return false;
                }
                // 站外链接交给系统浏览器
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    onLoadFailed();
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                onLoadFailed();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                offlineShown = false;
                retriesLeft = AUTO_RETRY;
            }
        });

        // 处理 target=_blank / window.open：仍然在当前 WebView 里打开
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                final WebView child = new WebView(MainActivity.this);
                child.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                        web.loadUrl(request.getUrl().toString());
                        child.destroy();
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(child);
                resultMsg.sendToTarget();
                return true;
            }
        });

        web.loadUrl(START_URL);
    }

    /** 服务没起来（或被容器重启打断）时：显示提示 + 自动重试几次 */
    private void onLoadFailed() {
        if (offlineShown) {
            return;
        }
        offlineShown = true;
        web.setBackgroundColor(Color.WHITE);
        web.loadDataWithBaseURL(null, offlineHtml(), "text/html", "utf-8", null);
        scheduleRetry();
    }

    private void scheduleRetry() {
        if (retriesLeft <= 0) {
            return;
        }
        retriesLeft--;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (offlineShown) {
                    web.loadUrl(START_URL);
                }
            }
        }, RETRY_DELAY_MS);
    }

    private String offlineHtml() {
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;"
                + "font-family:-apple-system,'PingFang SC','Microsoft YaHei',sans-serif;background:#f5f6f8;color:#333}"
                + ".box{max-width:520px;padding:28px 22px;text-align:center}"
                + "h2{font-size:20px;margin:0 0 10px}p{font-size:14px;line-height:1.7;color:#666;margin:8px 0}"
                + "code{background:#eceef2;padding:2px 6px;border-radius:4px;font-size:13px;color:#c2185b}"
                + "button{margin-top:18px;padding:12px 26px;font-size:15px;border:0;border-radius:24px;"
                + "background:#1e88e5;color:#fff}"
                + "</style></head><body><div class='box'>"
                + "<h2>本地服务没启动</h2>"
                + "<p>这个 App 只是外壳，数据由手机上的 jm-web 服务提供。</p>"
                + "<p>先启动服务：<br><code>sh /sdcard/dsh/jm-web/start.sh</code></p>"
                + "<p>服务起来后点下面的按钮，或等 3 秒自动重试。</p>"
                + "<button onclick=\"location.href='" + START_URL + "'\">重试</button>"
                + "</div></body></html>";
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (web != null && web.canGoBack()) {
                web.goBack();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
