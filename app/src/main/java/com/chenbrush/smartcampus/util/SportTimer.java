package com.chenbrush.smartcampus.util;

/**
 * 运动计时的纯 Java 状态机。
 *
 * <p>运行时长由单调时钟的起止时间计算，暂停区间不会计入。调用方负责传入
 * 单调递增的毫秒时间，因此该类不依赖 Android API，可直接进行 JVM 单元测试。</p>
 */
public final class SportTimer {

    private static final long NOT_RUNNING = -1L;

    private long accumulatedMillis;
    private long runningSinceMillis = NOT_RUNNING;
    private boolean stopped;

    /**
     * 恢复保存的计时状态。若保存时正在运行，则从 {@code nowMillis} 继续计时，
     * 页面重建所耗费的时间不计入运动时长。
     */
    public void restore(
            long elapsedMillis,
            boolean wasRunning,
            boolean wasStopped,
            long nowMillis
    ) {
        requireNonNegative(elapsedMillis, "Elapsed time");
        requireNonNegative(nowMillis, "Clock time");
        accumulatedMillis = elapsedMillis;
        stopped = wasStopped;
        runningSinceMillis = wasRunning && !wasStopped ? nowMillis : NOT_RUNNING;
    }

    public void start(long nowMillis) {
        requireNonNegative(nowMillis, "Clock time");
        if (stopped) {
            throw new IllegalStateException("A stopped timer cannot be restarted");
        }
        if (runningSinceMillis == NOT_RUNNING) {
            runningSinceMillis = nowMillis;
        }
    }

    public void pause(long nowMillis) {
        requireNonNegative(nowMillis, "Clock time");
        if (runningSinceMillis != NOT_RUNNING) {
            accumulatedMillis = saturatingAdd(
                    accumulatedMillis,
                    elapsedSinceStart(nowMillis)
            );
            runningSinceMillis = NOT_RUNNING;
        }
    }

    public void stop(long nowMillis) {
        requireNonNegative(nowMillis, "Clock time");
        if (stopped) {
            return;
        }
        pause(nowMillis);
        stopped = true;
    }

    public long elapsedMillis(long nowMillis) {
        requireNonNegative(nowMillis, "Clock time");
        if (runningSinceMillis == NOT_RUNNING) {
            return accumulatedMillis;
        }
        return saturatingAdd(accumulatedMillis, elapsedSinceStart(nowMillis));
    }

    public boolean isRunning() {
        return runningSinceMillis != NOT_RUNNING;
    }

    public boolean isStopped() {
        return stopped;
    }

    private long elapsedSinceStart(long nowMillis) {
        // 单调时钟正常情况下不会倒退；即使测试时钟或平台实现异常，也不能倒扣时长。
        return Math.max(0L, nowMillis - runningSinceMillis);
    }

    private static long saturatingAdd(long left, long right) {
        if (Long.MAX_VALUE - left <= right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private static void requireNonNegative(long value, String name) {
        if (value < 0L) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
    }
}
