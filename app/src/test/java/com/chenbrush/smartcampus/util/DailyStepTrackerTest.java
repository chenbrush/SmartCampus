package com.chenbrush.smartcampus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class DailyStepTrackerTest {

    private static final String TODAY = "2026-12-30";
    private static final String TOMORROW = "2026-12-31";

    @Test
    public void sensorTotalIsConvertedToIncrementsForToday() {
        DailyStepTracker tracker = new DailyStepTracker(null, 0, -1L, TODAY);

        DailyStepTracker.Snapshot anchored = tracker.onSensorStep(TODAY, 10_000L);
        DailyStepTracker.Snapshot walked = tracker.onSensorStep(TODAY, 10_125L);

        assertEquals(0, anchored.getTodaySteps());
        assertEquals(10_000L, anchored.getLastSensorTotal());
        assertEquals(125, walked.getTodaySteps());
        assertEquals(10_125L, walked.getLastSensorTotal());
    }

    @Test
    public void persistedAnchorCountsStepsTakenWhileAppWasStopped() {
        DailyStepTracker tracker =
                new DailyStepTracker(TODAY, 2_000, 50_000L, TODAY);

        DailyStepTracker.Snapshot state = tracker.onSensorStep(TODAY, 50_340L);

        assertEquals(2_340, state.getTodaySteps());
        assertEquals(50_340L, state.getLastSensorTotal());
    }

    @Test
    public void newDateClearsPreviousDayAndAnchorsAtFirstEvent() {
        DailyStepTracker tracker =
                new DailyStepTracker(TODAY, 8_000, 50_000L, TODAY);

        DailyStepTracker.Snapshot state = tracker.onSensorStep(TOMORROW, 52_000L);

        assertEquals(TOMORROW, state.getTrackingDate());
        assertEquals(0, state.getTodaySteps());
        assertEquals(52_000L, state.getLastSensorTotal());
    }

    @Test
    public void refreshDateClearsStaleStepsWithoutWaitingForSensorEvent() {
        DailyStepTracker tracker =
                new DailyStepTracker(TODAY, 8_000, 50_000L, TODAY);

        DailyStepTracker.Snapshot state = tracker.refreshDate(TOMORROW);

        assertEquals(0, state.getTodaySteps());
        assertEquals(DailyStepTracker.NO_SENSOR_ANCHOR, state.getLastSensorTotal());
    }

    @Test
    public void sensorResetAfterRebootKeepsExistingStepsAndRebases() {
        DailyStepTracker tracker =
                new DailyStepTracker(TODAY, 3_000, 50_000L, TODAY);

        DailyStepTracker.Snapshot afterReboot = tracker.onSensorStep(TODAY, 40L);
        DailyStepTracker.Snapshot walked = tracker.onSensorStep(TODAY, 65L);

        assertEquals(3_000, afterReboot.getTodaySteps());
        assertEquals(40L, afterReboot.getLastSensorTotal());
        assertEquals(3_025, walked.getTodaySteps());
        assertEquals(65L, walked.getLastSensorTotal());
    }

    @Test
    public void manualEntryIsRetainedAndBecomesNewSensorBaseline() {
        DailyStepTracker tracker =
                new DailyStepTracker(TODAY, 100, 10_000L, TODAY);

        DailyStepTracker.Snapshot manual = tracker.onManualSteps(TODAY, 4_500);
        DailyStepTracker.Snapshot firstEvent = tracker.onSensorStep(TODAY, 20_000L);
        DailyStepTracker.Snapshot walked = tracker.onSensorStep(TODAY, 20_030L);

        assertEquals(4_500, manual.getTodaySteps());
        assertEquals(DailyStepTracker.NO_SENSOR_ANCHOR, manual.getLastSensorTotal());
        assertEquals(4_500, firstEvent.getTodaySteps());
        assertEquals(4_530, walked.getTodaySteps());
    }

    @Test
    public void legacyValueWithoutDateIsPreservedUntilNextSensorAnchor() {
        DailyStepTracker tracker = new DailyStepTracker(null, 1_234, -1L, TODAY);

        assertEquals(1_234, tracker.snapshot().getTodaySteps());
        DailyStepTracker.Snapshot anchored = tracker.onSensorStep(TODAY, 90_000L);
        assertEquals(1_234, anchored.getTodaySteps());
        assertEquals(90_000L, anchored.getLastSensorTotal());
    }

    @Test
    public void invalidSensorAndManualValuesAreRejected() {
        DailyStepTracker tracker = new DailyStepTracker(null, 0, -1L, TODAY);

        assertThrows(
                IllegalArgumentException.class,
                () -> tracker.onSensorStep(TODAY, -1L)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> tracker.onManualSteps(TODAY, -1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new DailyStepTracker(null, 0, -1L, "2026-02-30")
        );
    }

    @Test
    public void dailyStepsSaturateInsteadOfOverflowing() {
        DailyStepTracker tracker =
                new DailyStepTracker(TODAY, Integer.MAX_VALUE, 10L, TODAY);

        DailyStepTracker.Snapshot state = tracker.onSensorStep(TODAY, 20L);

        assertEquals(Integer.MAX_VALUE, state.getTodaySteps());
        assertEquals(20L, state.getLastSensorTotal());
    }
}
