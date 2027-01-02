package com.chenbrush.smartcampus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SportTimerTest {

    @Test
    public void elapsedTimeIsCalculatedFromMonotonicClock() {
        SportTimer timer = new SportTimer();

        timer.start(1_000L);

        assertTrue(timer.isRunning());
        assertEquals(0L, timer.elapsedMillis(1_000L));
        assertEquals(9_250L, timer.elapsedMillis(10_250L));
    }

    @Test
    public void pausedIntervalIsNotIncludedAfterResuming() {
        SportTimer timer = new SportTimer();
        timer.start(1_000L);
        timer.pause(6_000L);

        assertFalse(timer.isRunning());
        assertEquals(5_000L, timer.elapsedMillis(20_000L));

        timer.start(20_000L);

        assertEquals(7_500L, timer.elapsedMillis(22_500L));
    }

    @Test
    public void duplicateStartAndPauseCallsDoNotChangeElapsedTime() {
        SportTimer timer = new SportTimer();
        timer.start(1_000L);
        timer.start(2_000L);
        timer.pause(5_000L);
        timer.pause(8_000L);

        assertEquals(4_000L, timer.elapsedMillis(10_000L));
    }

    @Test
    public void stopFreezesFinalDurationAndPreventsRestart() {
        SportTimer timer = new SportTimer();
        timer.start(1_000L);

        timer.stop(4_500L);
        timer.stop(9_000L);

        assertTrue(timer.isStopped());
        assertFalse(timer.isRunning());
        assertEquals(3_500L, timer.elapsedMillis(20_000L));
        assertThrows(IllegalStateException.class, () -> timer.start(20_000L));
    }

    @Test
    public void restoreKeepsPausedAndStoppedStates() {
        SportTimer paused = new SportTimer();
        paused.restore(12_000L, false, false, 50_000L);
        SportTimer stopped = new SportTimer();
        stopped.restore(8_000L, false, true, 50_000L);

        assertFalse(paused.isRunning());
        assertEquals(12_000L, paused.elapsedMillis(60_000L));
        assertTrue(stopped.isStopped());
        assertEquals(8_000L, stopped.elapsedMillis(60_000L));
    }

    @Test
    public void restoreOfRunningTimerContinuesFromRecreationTime() {
        SportTimer timer = new SportTimer();

        timer.restore(12_000L, true, false, 50_000L);

        assertTrue(timer.isRunning());
        assertEquals(13_250L, timer.elapsedMillis(51_250L));
    }

    @Test
    public void clockGoingBackwardsNeverSubtractsElapsedTime() {
        SportTimer timer = new SportTimer();
        timer.start(10_000L);

        assertEquals(0L, timer.elapsedMillis(9_000L));

        timer.pause(8_000L);
        assertEquals(0L, timer.elapsedMillis(7_000L));
    }

    @Test
    public void negativeClockValuesAreRejected() {
        SportTimer timer = new SportTimer();

        assertThrows(IllegalArgumentException.class, () -> timer.start(-1L));
        assertThrows(IllegalArgumentException.class, () -> timer.pause(-1L));
        assertThrows(IllegalArgumentException.class, () -> timer.stop(-1L));
        assertThrows(IllegalArgumentException.class, () -> timer.elapsedMillis(-1L));
    }
}
