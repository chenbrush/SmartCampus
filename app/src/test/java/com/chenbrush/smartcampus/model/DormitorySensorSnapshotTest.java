package com.chenbrush.smartcampus.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DormitorySensorSnapshotTest {

    @Test
    public void numericReading_acceptsFiniteNumbersAndSanitizesUnit() {
        DormitorySensorSnapshot.Reading reading =
                DormitorySensorSnapshot.Reading.fromNumeric(" 21.5 ", " ℃\n");

        assertTrue(reading.hasValue());
        assertEquals("21.5", reading.getValue());
        assertEquals("℃", reading.getUnit());
    }

    @Test
    public void numericReading_rejectsBlankNonNumericAndUnboundedValues() {
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric(null, null).hasValue());
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric("  ", "%").hasValue());
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric("abc", "%").hasValue());
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric("NaN", "%").hasValue());
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric("Infinity", "%").hasValue());
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric(
                "123456789012345678901234567890123",
                "%"
        ).hasValue());
        assertFalse(DormitorySensorSnapshot.Reading.fromNumeric("1\n2", "%").hasValue());
    }

    @Test
    public void switchParsing_recognizesOnlyExplicitOnAndOffStates() {
        assertEquals(
                DormitorySensorSnapshot.SwitchState.OFF,
                DormitorySensorSnapshot.parseSwitch("0")
        );
        assertEquals(
                DormitorySensorSnapshot.SwitchState.ON,
                DormitorySensorSnapshot.parseSwitch("1.0")
        );
        assertEquals(
                DormitorySensorSnapshot.SwitchState.ON,
                DormitorySensorSnapshot.parseSwitch(" TRUE ")
        );
        assertEquals(
                DormitorySensorSnapshot.SwitchState.OFF,
                DormitorySensorSnapshot.parseSwitch("关闭")
        );
        assertEquals(
                DormitorySensorSnapshot.SwitchState.UNKNOWN,
                DormitorySensorSnapshot.parseSwitch("2")
        );
        assertEquals(
                DormitorySensorSnapshot.SwitchState.UNKNOWN,
                DormitorySensorSnapshot.parseSwitch("unknown")
        );
        assertEquals(
                DormitorySensorSnapshot.SwitchState.UNKNOWN,
                DormitorySensorSnapshot.parseSwitch(null)
        );
    }

    @Test
    public void switchReading_discardsUnrecognizedCloudValue() {
        DormitorySensorSnapshot.Reading on = DormitorySensorSnapshot.Reading.fromSwitch(
                "1",
                ""
        );
        DormitorySensorSnapshot.Reading invalid =
                DormitorySensorSnapshot.Reading.fromSwitch("2", "");

        assertTrue(on.hasValue());
        assertEquals(DormitorySensorSnapshot.SwitchState.ON, on.toSwitchState());
        assertFalse(invalid.hasValue());
        assertEquals(DormitorySensorSnapshot.SwitchState.UNKNOWN, invalid.toSwitchState());
    }

    @Test
    public void error_keepsLatestReadingsAndTimestamp() {
        DormitorySensorSnapshot.Reading temperature =
                DormitorySensorSnapshot.Reading.fromNumeric("21", null);
        DormitorySensorSnapshot.Reading humidity =
                DormitorySensorSnapshot.Reading.fromNumeric("43", null);
        DormitorySensorSnapshot.Reading fan =
                DormitorySensorSnapshot.Reading.fromSwitch("0", null);
        DormitorySensorSnapshot success = DormitorySensorSnapshot.success(
                temperature,
                humidity,
                DormitorySensorSnapshot.Reading.empty(),
                fan,
                DormitorySensorSnapshot.Reading.fromSwitch("1", null),
                1_700_000_000_000L
        );

        DormitorySensorSnapshot failed = DormitorySensorSnapshot.error(
                success,
                DormitorySensorSnapshot.ErrorReason.NETWORK
        );

        assertEquals(DormitorySensorSnapshot.LoadState.ERROR, failed.getLoadState());
        assertEquals(DormitorySensorSnapshot.ErrorReason.NETWORK, failed.getErrorReason());
        assertEquals(success.getUpdatedAtMillis(), failed.getUpdatedAtMillis());
        assertEquals(DormitorySensorSnapshot.SwitchState.OFF, failed.getFanState());
        assertEquals(DormitorySensorSnapshot.SwitchState.ON, failed.getLampState());
        assertSame(temperature, failed.getTemperature());
        assertNull(failed.getLight().getValue());
        assertTrue(failed.hasData());
    }

    @Test
    public void loadingAndEmptySuccessDoNotClaimFreshData() {
        DormitorySensorSnapshot loading = DormitorySensorSnapshot.loading();
        DormitorySensorSnapshot emptySuccess = DormitorySensorSnapshot.success(
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                1_700_000_000_000L
        );

        assertEquals(DormitorySensorSnapshot.LoadState.LOADING, loading.getLoadState());
        assertFalse(loading.hasData());
        assertEquals(DormitorySensorSnapshot.LoadState.SUCCESS, emptySuccess.getLoadState());
        assertFalse(emptySuccess.hasData());
    }

    @Test
    public void control_isAvailableOnlyWhenFreshPollConfirmsOnlineAndValidSwitches() {
        DormitorySensorSnapshot.Reading temperature =
                DormitorySensorSnapshot.Reading.fromNumeric("21", null);
        DormitorySensorSnapshot.Reading fan =
                DormitorySensorSnapshot.Reading.fromSwitch("0", null);
        DormitorySensorSnapshot.Reading lamp =
                DormitorySensorSnapshot.Reading.fromSwitch("1", null);
        DormitorySensorSnapshot online = DormitorySensorSnapshot.success(
                temperature,
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                fan,
                lamp,
                DormitorySensorSnapshot.ConnectionState.ONLINE,
                1_700_000_000_000L
        );
        DormitorySensorSnapshot offline = DormitorySensorSnapshot.success(
                temperature,
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                fan,
                lamp,
                DormitorySensorSnapshot.ConnectionState.OFFLINE,
                1_700_000_000_000L
        );
        DormitorySensorSnapshot unknownFan = DormitorySensorSnapshot.success(
                temperature,
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                lamp,
                DormitorySensorSnapshot.ConnectionState.ONLINE,
                1_700_000_000_000L
        );

        assertTrue(online.canControlFan());
        assertTrue(online.canControlLamp());
        assertFalse(offline.canControlFan());
        assertFalse(offline.canControlLamp());
        assertFalse(unknownFan.canControlFan());
        assertTrue(unknownFan.canControlLamp());
        assertFalse(DormitorySensorSnapshot.loading().canControlFan());
    }

    @Test
    public void error_invalidatesOnlineControlStateWhileKeepingLastReadings() {
        DormitorySensorSnapshot.Reading fan =
                DormitorySensorSnapshot.Reading.fromSwitch("1", null);
        DormitorySensorSnapshot online = DormitorySensorSnapshot.success(
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                DormitorySensorSnapshot.Reading.empty(),
                fan,
                fan,
                DormitorySensorSnapshot.ConnectionState.ONLINE,
                1_700_000_000_000L
        );

        DormitorySensorSnapshot failed = DormitorySensorSnapshot.error(
                online,
                DormitorySensorSnapshot.ErrorReason.NETWORK
        );

        assertEquals(
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                failed.getConnectionState()
        );
        assertEquals(DormitorySensorSnapshot.SwitchState.ON, failed.getFanState());
        assertFalse(failed.canControlFan());
        assertFalse(failed.canControlLamp());
    }
}
