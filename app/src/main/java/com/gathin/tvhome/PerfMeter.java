package com.gathin.tvhome;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.view.Display;
import android.view.FrameMetrics;
import android.view.Window;

import java.util.Arrays;

/**
 * Lightweight, event-driven frame statistics for Home: uses Window.OnFrameMetricsAvailableListener
 * so it only records frames that are actually drawn (0 wakeups/sec while idle, unlike Choreographer).
 * The hold-Settings menu prints the summary, answering "how fast is the TV actually going" without ADB.
 */
final class PerfMeter {

    /** Last 128 rendered frames: enough to smooth out a scroll, short enough to react to a change. */
    private static final int SIZE = 128;

    private final long[] durationsMs = new long[SIZE];
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private int count;
    private int index;
    private long firstFrameAt = -1;
    private final long processStart = Process.getStartUptimeMillis();
    private Window attachedWindow;
    private float refreshRate = 60f;
    private long jankThresholdMs = 17L;

    private final Window.OnFrameMetricsAvailableListener listener = (window, frameMetrics, dropCountSinceLastInvocation) -> {
        long totalNanos = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION);
        if (totalNanos <= 0) return;
        long ms = Math.max(1L, (totalNanos + 500_000L) / 1_000_000L);
        durationsMs[index] = ms;
        index = (index + 1) % SIZE;
        if (count < SIZE) count++;
    };

    void start(Window window) {
        if (window == null || attachedWindow == window) return;
        stop();
        Display display = window.getWindowManager() != null ? window.getWindowManager().getDefaultDisplay() : null;
        if (display != null && display.getRefreshRate() >= 24f) {
            refreshRate = display.getRefreshRate();
            jankThresholdMs = Math.max(1L, (long) Math.ceil(1000.0 / refreshRate));
        }
        attachedWindow = window;
        window.addOnFrameMetricsAvailableListener(listener, mainHandler);
    }

    void stop() {
        Window window = attachedWindow;
        if (window == null) return;
        attachedWindow = null;
        try {
            window.removeOnFrameMetricsAvailableListener(listener);
        } catch (IllegalArgumentException ignored) {
            // already detached on some Android 8/9 builds
        }
    }

    /** Called from Home's first pre-draw: the gap to the process start is the cold start time. */
    void markFirstFrame() {
        if (firstFrameAt < 0) firstFrameAt = SystemClock.uptimeMillis();
    }

    /** A human-readable block for the performance dialog; empty numbers read as "no data yet". */
    String summary(Context context) {
        if (count < 2) return context.getString(R.string.perf_warming_up);
        long[] sorted = Arrays.copyOf(durationsMs, count);
        Arrays.sort(sorted);
        long sum = 0;
        int jank = 0;
        double frameBudgetMs = 1000.0 / refreshRate;
        double effectiveSum = 0;
        for (int i = 0; i < count; i++) {
            long ms = sorted[i];
            sum += ms;
            effectiveSum += Math.max(frameBudgetMs, ms);
            if (ms > jankThresholdMs) jank++;
        }
        double average = (double) sum / count;
        double fps = Math.min(refreshRate, 1000.0 / (effectiveSum / count));
        long p95 = sorted[Math.min(count - 1, (int) (count * 0.95))];
        long worst = sorted[count - 1];
        long startup = firstFrameAt > 0 ? firstFrameAt - processStart : -1;

        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);

        StringBuilder text = new StringBuilder();
        text.append(context.getString(R.string.perf_fps, fps)).append('\n');
        text.append(context.getString(R.string.perf_frame, average, p95, worst)).append('\n');
        text.append(context.getString(R.string.perf_jank, jank * 100.0 / count)).append('\n');
        text.append(startup > 0
                ? context.getString(R.string.perf_startup, startup)
                : context.getString(R.string.perf_startup_unknown)).append('\n');
        text.append(context.getString(R.string.perf_memory, usedMb));
        return text.toString();
    }
}
