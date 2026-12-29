package com.chenbrush.smartcampus.network;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.chenbrush.smartcampus.model.DormitorySensorSnapshot;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 解析 NLE 云平台登录与传感器响应。
 *
 * <p>云端会把同一传感器的 Value 时而返回数字、时而返回字符串，因此这里以 JSON 树读取，
 * 不依赖随包 SDK 中固定为 String 的实体字段。</p>
 */
final class DormitoryCloudPayloadParser {

    private DormitoryCloudPayloadParser() {
    }

    static final class SensorTags {

        @NonNull
        final String temperature;
        @NonNull
        final String humidity;
        @NonNull
        final String light;
        @NonNull
        final String fan;
        @NonNull
        final String lamp;

        SensorTags(
                @Nullable String temperature,
                @Nullable String humidity,
                @Nullable String light,
                @Nullable String fan,
                @Nullable String lamp
        ) {
            this.temperature = normalizedTag(temperature);
            this.humidity = normalizedTag(humidity);
            this.light = normalizedTag(light);
            this.fan = normalizedTag(fan);
            this.lamp = normalizedTag(lamp);
        }

        @NonNull
        private static String normalizedTag(@Nullable String tag) {
            return tag == null ? "" : tag.trim();
        }
    }

    /**
     * 返回登录令牌；响应非成功状态、缺少令牌或格式异常时返回 null。
     */
    @Nullable
    static String parseAccessToken(@Nullable String body) {
        JsonObject root = parseSuccessfulRoot(body);
        if (root == null) {
            return null;
        }
        JsonObject result = asObject(root.get("ResultObj"));
        if (result == null) {
            return null;
        }
        String token = primitiveText(result.get("AccessToken"));
        if (token == null) {
            return null;
        }
        token = token.trim();
        return token.isEmpty() ? null : token;
    }

    /**
     * 解析五项传感器。接口成功但五项均不可用时仍返回空读数快照，由调用方决定是否保留旧值。
     */
    @Nullable
    static DormitorySensorSnapshot parseSensorSnapshot(
            @Nullable String body,
            @NonNull SensorTags tags,
            long updatedAtMillis
    ) {
        return parseSensorSnapshot(
                body,
                tags,
                DormitorySensorSnapshot.ConnectionState.UNKNOWN,
                updatedAtMillis
        );
    }

    @Nullable
    static DormitorySensorSnapshot parseSensorSnapshot(
            @Nullable String body,
            @NonNull SensorTags tags,
            @NonNull DormitorySensorSnapshot.ConnectionState connectionState,
            long updatedAtMillis
    ) {
        JsonObject root = parseSuccessfulRoot(body);
        if (root == null) {
            return null;
        }
        JsonElement resultElement = root.get("ResultObj");
        if (resultElement == null || !resultElement.isJsonArray()) {
            return null;
        }

        Map<String, JsonObject> sensorsByTag = new HashMap<>();
        JsonArray sensors = resultElement.getAsJsonArray();
        for (JsonElement element : sensors) {
            JsonObject sensor = asObject(element);
            if (sensor == null) {
                continue;
            }
            String rawTag = primitiveText(sensor.get("ApiTag"));
            if (rawTag == null || rawTag.trim().isEmpty()) {
                continue;
            }
            sensorsByTag.put(rawTag.trim(), sensor);
        }

        DormitorySensorSnapshot.Reading temperature = numericReading(
                sensorsByTag.get(tags.temperature)
        );
        DormitorySensorSnapshot.Reading humidity = numericReading(
                sensorsByTag.get(tags.humidity)
        );
        DormitorySensorSnapshot.Reading light = numericReading(
                sensorsByTag.get(tags.light)
        );
        DormitorySensorSnapshot.Reading fan = switchReading(
                sensorsByTag.get(tags.fan)
        );
        DormitorySensorSnapshot.Reading lamp = switchReading(
                sensorsByTag.get(tags.lamp)
        );

        return DormitorySensorSnapshot.success(
                temperature,
                humidity,
                light,
                fan,
                lamp,
                connectionState,
                updatedAtMillis
        );
    }

    /**
     * 从 Devices/Status 响应中读取指定设备的在线状态；目标设备缺失或字段异常时返回 UNKNOWN。
     */
    @NonNull
    static DormitorySensorSnapshot.ConnectionState parseConnectionState(
            @Nullable String body,
            @Nullable String deviceId
    ) {
        if (body == null || deviceId == null || deviceId.trim().isEmpty()) {
            return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
        }
        try {
            JsonObject root = parseSuccessfulRoot(body);
            if (root == null) {
                return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
            }
            JsonElement resultElement = root.get("ResultObj");
            if (resultElement == null || resultElement.isJsonNull()) {
                return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
            }

            String targetDeviceId = deviceId.trim();
            if (resultElement.isJsonObject()) {
                return parseDeviceState(resultElement.getAsJsonObject(), targetDeviceId);
            }
            if (!resultElement.isJsonArray()) {
                return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
            }
            for (JsonElement element : resultElement.getAsJsonArray()) {
                JsonObject state = asObject(element);
                if (state == null) {
                    continue;
                }
                String rawDeviceId = primitiveText(state.get("DeviceID"));
                if (rawDeviceId != null && rawDeviceId.trim().equals(targetDeviceId)) {
                    return parseDeviceState(state, targetDeviceId);
                }
            }
        } catch (RuntimeException ignored) {
            return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
        }
        return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
    }

    /**
     * NLE 控制接口仅在 Status 为 0 时接受指令；ResultObj 可能是任务 ID 或空值。
     */
    static boolean parseControlAccepted(@Nullable String body) {
        return parseSuccessfulRoot(body) != null;
    }

    @NonNull
    private static DormitorySensorSnapshot.ConnectionState parseDeviceState(
            @NonNull JsonObject state,
            @NonNull String targetDeviceId
    ) {
        String rawDeviceId = primitiveText(state.get("DeviceID"));
        if (rawDeviceId == null || !rawDeviceId.trim().equals(targetDeviceId)) {
            return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
        }
        Boolean online = booleanValue(state.get("IsOnline"));
        if (online == null) {
            return DormitorySensorSnapshot.ConnectionState.UNKNOWN;
        }
        return online
                ? DormitorySensorSnapshot.ConnectionState.ONLINE
                : DormitorySensorSnapshot.ConnectionState.OFFLINE;
    }

    @Nullable
    private static JsonObject parseSuccessfulRoot(@Nullable String body) {
        if (body == null || body.trim().isEmpty()) {
            return null;
        }
        JsonElement parsed = new JsonParser().parse(body);
        JsonObject root = asObject(parsed);
        if (root == null) {
            return null;
        }
        Integer status = integerValue(root.get("Status"));
        return status != null && status == 0 ? root : null;
    }

    @NonNull
    private static DormitorySensorSnapshot.Reading numericReading(
            @Nullable JsonObject sensor
    ) {
        if (sensor == null) {
            return DormitorySensorSnapshot.Reading.empty();
        }
        return DormitorySensorSnapshot.Reading.fromNumeric(
                primitiveText(sensor.get("Value")),
                primitiveText(sensor.get("Unit"))
        );
    }

    @NonNull
    private static DormitorySensorSnapshot.Reading switchReading(
            @Nullable JsonObject sensor
    ) {
        if (sensor == null) {
            return DormitorySensorSnapshot.Reading.empty();
        }
        return DormitorySensorSnapshot.Reading.fromSwitch(
                primitiveText(sensor.get("Value")),
                primitiveText(sensor.get("Unit"))
        );
    }

    @Nullable
    private static JsonObject asObject(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull() || !element.isJsonObject()) {
            return null;
        }
        return element.getAsJsonObject();
    }

    @Nullable
    private static Integer integerValue(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isNumber() && !primitive.isString()) {
            return null;
        }
        try {
            return primitive.getAsInt();
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Nullable
    private static Boolean booleanValue(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        String rawValue = primitiveText(primitive);
        if (rawValue == null) {
            return null;
        }
        String normalized = rawValue.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(normalized) || "1".equals(normalized)) {
            return Boolean.TRUE;
        }
        if ("false".equals(normalized) || "0".equals(normalized)) {
            return Boolean.FALSE;
        }
        return null;
    }

    /**
     * 将 JSON 数字、字符串或布尔值转成原始文本；对象、数组和 null 不参与读数解析。
     */
    @Nullable
    private static String primitiveText(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        try {
            return element.getAsString();
        } catch (UnsupportedOperationException | NumberFormatException ignored) {
            return null;
        }
    }
}
