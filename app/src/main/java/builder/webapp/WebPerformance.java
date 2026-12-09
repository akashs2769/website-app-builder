package builder.webapp;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.FrameMetrics;
import android.view.Window;

final class WebPerformance {
    private static final String TAG = "WebsitePerformance";
    private final Window window;
    private final boolean enabled;
    private final long activityStart = SystemClock.elapsedRealtime();
    private long requestStart;
    private long pageStart;
    private boolean firstCommit = true;
    private boolean failed;
    private Frames frames;

    WebPerformance(Window window, boolean enabled) {
        this.window = window;
        this.enabled = enabled;
    }

    boolean isEnabled() {
        return enabled;
    }

    void webViewCreated() {
        if (enabled) logElapsed("webview_created_ms", activityStart);
    }

    void loadRequested() {
        if (enabled) requestStart = SystemClock.elapsedRealtime();
    }

    void pageStarted() {
        if (!enabled) return;
        long now = SystemClock.elapsedRealtime();
        pageStart = requestStart == 0 ? now : requestStart;
        requestStart = 0;
        failed = false;
    }

    void pageCommitted() {
        if (!enabled || failed) return;
        if (pageStart != 0) logElapsed("page_commit_ms", pageStart);
        if (firstCommit) {
            logElapsed("activity_to_first_commit_ms", activityStart);
            firstCommit = false;
        }
    }

    void pageFinished() {
        if (!enabled || failed || pageStart == 0) return;
        logElapsed("page_finished_ms", pageStart);
        pageStart = 0;
    }

    void loadFailed(int code) {
        if (!enabled) return;
        failed = true;
        requestStart = 0;
        Log.i(TAG, "load_error_code=" + code);
    }

    void rendererGone(boolean crashed) {
        if (enabled) Log.i(TAG, "renderer_crashed=" + crashed);
    }

    void resume() {
        if (enabled && Build.VERSION.SDK_INT >= 24) {
            frames = new Frames(window);
        }
    }

    void onScroll() {
        if (frames != null) frames.lastScroll = SystemClock.uptimeMillis();
    }

    void pause() {
        if (frames != null) {
            frames.close();
            frames = null;
        }
    }

    private static void logElapsed(String metric, long start) {
        Log.i(TAG, metric + "=" + (SystemClock.elapsedRealtime() - start));
    }

    @android.annotation.TargetApi(24)
    private static final class Frames implements Window.OnFrameMetricsAvailableListener {
        private final Window window;
        private final long budget;
        private long lastScroll = -1000;
        private int scrollFrames;
        private int overBudget;
        private int droppedReports;
        private long maxDuration;

        @SuppressWarnings("deprecation")
        Frames(Window window) {
            this.window = window;
            float refreshRate = window.getWindowManager().getDefaultDisplay().getRefreshRate();
            budget = Math.round(1_000_000_000d / Math.max(refreshRate, 1f));
            window.addOnFrameMetricsAvailableListener(this, new Handler(Looper.getMainLooper()));
        }

        @Override
        public void onFrameMetricsAvailable(Window window, FrameMetrics metrics, int dropped) {
            if (SystemClock.uptimeMillis() - lastScroll > 100) return;
            long duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION);
            if (duration < 0) return;
            scrollFrames++;
            if (duration > budget) overBudget++;
            maxDuration = Math.max(maxDuration, duration);
            droppedReports += dropped;
        }

        void close() {
            window.removeOnFrameMetricsAvailableListener(this);
            if (scrollFrames != 0) {
                Log.i(TAG, "scroll_frames=" + scrollFrames + " over_budget=" + overBudget
                        + " max_ms=" + maxDuration / 1_000_000 + " dropped_reports=" + droppedReports);
            }
        }
    }
}
