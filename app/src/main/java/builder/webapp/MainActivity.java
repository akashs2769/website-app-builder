package builder.webapp;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

public class MainActivity extends Activity {
    private FrameLayout root;
    private ProgressBar progress;
    private WebView web;
    private AlertDialog errorDialog;
    private WebPerformance performance;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        performance = new WebPerformance(getWindow(),
                (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0);
        root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        int height = Math.round(3 * getResources().getDisplayMetrics().density);
        root.addView(progress, new FrameLayout.LayoutParams(-1, height, Gravity.TOP));
        setContentView(root);
        openWebView(state);
    }

    private void openWebView(Bundle state) {
        web = new WebView(this);
        performance.webViewCreated();
        root.addView(web, 0, new FrameLayout.LayoutParams(-1, -1));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(web, getResources().getBoolean(R.bool.third_party_cookies));
        if (performance.isEnabled()) {
            web.setOnScrollChangeListener((view, x, y, oldX, oldY) -> performance.onScroll());
        }
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int value) {
                if (view != web) return;
                if (progress.getProgress() != value) progress.setProgress(value);
                int visibility = value == 100 ? View.GONE : View.VISIBLE;
                if (progress.getVisibility() != visibility) progress.setVisibility(visibility);
            }
        });
        web.setWebViewClient(new StoreClient());
        performance.loadRequested();
        if (state == null || web.restoreState(state) == null) {
            web.loadUrl(getString(R.string.website_url));
        }
    }

    private final class StoreClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return route(request.getUrl(), request.isForMainFrame() && request.hasGesture());
        }

        // Android 6 invokes the legacy callback without frame or gesture information.
        @Override
        @SuppressWarnings("deprecation")
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return route(Uri.parse(url), false);
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (view == web) performance.pageStarted();
        }

        @Override
        public void onPageCommitVisible(WebView view, String url) {
            if (view == web) performance.pageCommitted();
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (view == web) performance.pageFinished();
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (view != web || !request.isForMainFrame()) return;
            performance.loadFailed(error.getErrorCode());
            showError("Unable to load the page. Check your connection.", "Go to home", () -> {
                performance.loadRequested();
                view.loadUrl(getString(R.string.website_url));
            });
        }

        @Override
        @TargetApi(26)
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (view == web) {
                performance.rendererGone(detail.didCrash());
                destroyWebView();
                showError("The web page closed unexpectedly.", "Open home", () -> openWebView(null));
            }
            return true;
        }
    }

    private boolean route(Uri uri, boolean externalAllowed) {
        String scheme = uri.getScheme();
        if ("https".equalsIgnoreCase(scheme)) return false;
        if (externalAllowed && ("tel".equals(scheme) || "mailto".equals(scheme)
                || "whatsapp".equals(scheme) || "upi".equals(scheme))) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(this, "No compatible app installed", Toast.LENGTH_SHORT).show();
            }
        }
        return true;
    }

    private void showError(String message, String action, Runnable retry) {
        progress.setVisibility(View.GONE);
        if (isFinishing() || isDestroyed()) return;
        if (errorDialog != null) errorDialog.dismiss();
        errorDialog = new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton(action, (dialog, which) -> retry.run())
                .setNegativeButton("Close", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
        performance.resume();
    }

    @Override
    protected void onPause() {
        performance.pause();
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        if (web != null) web.saveState(state);
        super.onSaveInstanceState(state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (errorDialog != null) errorDialog.dismiss();
        destroyWebView();
        super.onDestroy();
    }

    private void destroyWebView() {
        if (web == null) return;
        WebView old = web;
        web = null;
        root.removeView(old);
        old.destroy();
    }
}
