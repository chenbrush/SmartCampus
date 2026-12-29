package com.chenbrush.smartcampus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.chenbrush.smartcampus.model.DormitorySensorSnapshot;

import org.junit.Test;

public class DormitoryCloudPayloadParserTest {

    private static final DormitoryCloudPayloadParser.SensorTags TAGS =
            new DormitoryCloudPayloadParser.SensorTags(
                    "m_temp",
                    "m_hum",
                    "m_light",
                    "m_fan",
                    "m_rotating_lamp"
            );

    @Test
    public void parseSensorSnapshot_readsNumericCloudValues() {
        String body = "{"
                + "\"Status\":0,\"StatusCode\":0,\"Msg\":\"\","
                + "\"ResultObj\":["
                + "{\"ApiTag\":\"m_temp\",\"Value\":21,\"Unit\":\"\"},"
                + "{\"ApiTag\":\"m_hum\",\"Value\":43,\"Unit\":\"\"},"
                + "{\"ApiTag\":\"m_light\",\"Value\":239,\"Unit\":\"\"},"
                + "{\"ApiTag\":\"m_fan\",\"Value\":0.0,\"Unit\":null},"
                + "{\"ApiTag\":\"m_rotating_lamp\",\"Value\":0,\"Unit\":null}"
                + "]}";

        DormitorySensorSnapshot snapshot =
                DormitoryCloudPayloadParser.parseSensorSnapshot(body, TAGS, 1234L);

        assertNotNull(snapshot);
        assertEquals(DormitorySensorSnapshot.LoadState.SUCCESS, snapshot.getLoadState());
        assertEquals(1234L, snapshot.getUpdatedAtMillis());
        assertEquals("21", snapshot.getTemperature().getValue());
        assertEquals("43", snapshot.getHumidity().getValue());
        assertEquals("239", snapshot.getLight().getValue());
        assertNull(snapshot.getTemperature().getUnit());
        assertEquals(DormitorySensorSnapshot.SwitchState.OFF, snapshot.getFanState());
        assertEquals(DormitorySensorSnapshot.SwitchState.OFF, snapshot.getLampState());
        assertTrue(snapshot.hasData());
    }

    @Test
    public void parseSensorSnapshot_readsStringValuesAndExplicitUnits() {
        String body = "{"
                + "\"Status\":0,"
                + "\"ResultObj\":["
                + "{\"ApiTag\":\"m_temp\",\"Value\":\"21.5\",\"Unit\":\"℃\"},"
                + "{\"ApiTag\":\"m_hum\",\"Value\":\"43.2\",\"Unit\":\"%\"},"
                + "{\"ApiTag\":\"m_light\",\"Value\":\"239\",\"Unit\":\"lx\"},"
                + "{\"ApiTag\":\"m_fan\",\"Value\":\"1\",\"Unit\":\"\"},"
                + "{\"ApiTag\":\"m_rotating_lamp\",\"Value\":true,\"Unit\":\"\"}"
                + "]}";

        DormitorySensorSnapshot snapshot =
                DormitoryCloudPayloadParser.parseSensorSnapshot(body, TAGS, 5678L);

        assertNotNull(snapshot);
        assertEquals("21.5", snapshot.getTemperature().getValue());
        assertEquals("℃", snapshot.getTemperature().getUnit());
        assertEquals("43.2", snapshot.getHumidity().getValue());
        assertEquals("%", snapshot.getHumidity().getUnit());
        assertEquals("239", snapshot.getLight().getValue());
        assertEquals("lx", snapshot.getLight().getUnit());
        assertEquals(DormitorySensorSnapshot.SwitchState.ON, snapshot.getFanState());
        assertEquals(DormitorySensorSnapshot.SwitchState.ON, snapshot.getLampState());
    }

    @Test
    public void parseSensorSnapshot_ignoresUnknownAndInvalidEntries() {
        String body = "{"
                + "\"Status\":0,"
                + "\"ResultObj\":["
                + "\"not-an-object\","
                + "{\"ApiTag\":\"other\",\"Value\":999},"
                + "{\"ApiTag\":\"m_temp\",\"Value\":\"not-a-number\",\"Unit\":\"℃\"},"
                + "{\"ApiTag\":\"m_hum\",\"Value\":43}"
                + "]}";

        DormitorySensorSnapshot snapshot =
                DormitoryCloudPayloadParser.parseSensorSnapshot(body, TAGS, 1L);

        assertNotNull(snapshot);
        assertFalse(snapshot.getTemperature().hasValue());
        assertEquals("43", snapshot.getHumidity().getValue());
        assertFalse(snapshot.getLight().hasValue());
        assertFalse(snapshot.getFan().hasValue());
        assertFalse(snapshot.getLamp().hasValue());
        assertTrue(snapshot.hasData());
    }

    @Test
    public void parseSensorSnapshot_returnsEmptySuccessWhenNoConfiguredTagMatches() {
        String body = "{"
                + "\"Status\":0,"
                + "\"ResultObj\":[{\"ApiTag\":\"unknown\",\"Value\":1}]"
                + "}";

        DormitorySensorSnapshot snapshot =
                DormitoryCloudPayloadParser.parseSensorSnapshot(body, TAGS, 1L);

        assertNotNull(snapshot);
        assertFalse(snapshot.hasData());
    }

    @Test
    public void parseSensorSnapshot_rejectsUnsuccessfulOrMalformedResponse() {
        assertNull(DormitoryCloudPayloadParser.parseSensorSnapshot(
                "{\"Status\":1,\"ResultObj\":[]}",
                TAGS,
                1L
        ));
        assertNull(DormitoryCloudPayloadParser.parseSensorSnapshot(
                "{\"Status\":0,\"ResultObj\":{}}",
                TAGS,
                1L
        ));
        assertNull(DormitoryCloudPayloadParser.parseSensorSnapshot("{}", TAGS, 1L));
        assertThrows(
                RuntimeException.class,
                () -> DormitoryCloudPayloadParser.parseSensorSnapshot(
                        "{\"Status\":",
                        TAGS,
                        1L
                )
        );
    }

    @Test
    public void parseAccessToken_readsOnlySuccessfulResponse() {
        assertEquals(
                "token-value",
                DormitoryCloudPayloadParser.parseAccessToken(
                        "{\"Status\":0,\"ResultObj\":{\"AccessToken\":\"token-value\"}}"
                )
        );
        assertNull(DormitoryCloudPayloadParser.parseAccessToken(
                "{\"Status\":1,\"ResultObj\":{\"AccessToken\":\"token-value\"}}"
        ));
        assertNull(DormitoryCloudPayloadParser.parseAccessToken(
                "{\"Status\":0,\"ResultObj\":{}}"
        ));
        assertNull(DormitoryCloudPayloadParser.parseAccessToken(""));
    }

    @Test
    public void parseConnectionState_readsOnlyTheRequestedDevice() {
        String body = "{"
                + "\"Status\":0,"
                + "\"ResultObj\":["
                + "{\"DeviceID\":100018968,\"IsOnline\":true},"
                + "{\"DeviceID\":100018969,\"IsOnline\":true}"
                + "]}";

        assertEquals(
                DormitorySensorSnapshot.ConnectionState.ONLINE,
                DormitoryCloudPayloadParser.parseConnectionState(body, "100018969")
        );
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.OFFLINE,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":0,\"ResultObj\":["
                                + "{\"DeviceID\":\"100018969\",\"IsOnline\":false}]}",
                        "100018969"
                )
        );
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.ONLINE,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":0,\"ResultObj\":"
                                + "{\"DeviceID\":100018969,\"IsOnline\":\"1\"}}",
                        "100018969"
                )
        );
    }

    @Test
    public void parseConnectionState_isConservativeWhenStatusIsMissingOrInvalid() {
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":0,\"ResultObj\":["
                                + "{\"DeviceID\":100018968,\"IsOnline\":true}]}",
                        "100018969"
                )
        );
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":0,\"ResultObj\":["
                                + "{\"DeviceID\":100018969}]}",
                        "100018969"
                )
        );
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":1,\"ResultObj\":["
                                + "{\"DeviceID\":100018969,\"IsOnline\":true}]}",
                        "100018969"
                )
        );
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":",
                        "100018969"
                )
        );
        assertEquals(
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                DormitoryCloudPayloadParser.parseConnectionState(
                        "{\"Status\":0,\"ResultObj\":[]}",
                        " "
                )
        );
    }

    @Test
    public void parseControlAccepted_requiresCloudSuccessStatus() {
        assertTrue(DormitoryCloudPayloadParser.parseControlAccepted(
                "{\"Status\":0,\"StatusCode\":0,\"ResultObj\":\"command-id\"}"
        ));
        assertTrue(DormitoryCloudPayloadParser.parseControlAccepted(
                "{\"Status\":0,\"ResultObj\":null}"
        ));
        assertFalse(DormitoryCloudPayloadParser.parseControlAccepted(
                "{\"Status\":1,\"Msg\":\"rejected\"}"
        ));
        assertFalse(DormitoryCloudPayloadParser.parseControlAccepted(""));
        assertThrows(
                RuntimeException.class,
                () -> DormitoryCloudPayloadParser.parseControlAccepted("{\"Status\":")
        );
    }
}
