package com.chenbrush.smartcampus.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * 寝室环境传感器的一次云端状态快照。
 *
 * <p>该对象不依赖 Android 视图或 NLE SDK，数值校验与开关解析可直接进行 JVM 单元测试。</p>
 */
public final class DormitorySensorSnapshot {

    public enum LoadState {
        LOADING,
        SUCCESS,
        ERROR
    }

    public enum ErrorReason {
        NONE,
        CONFIGURATION,
        AUTHENTICATION,
        NETWORK,
        CLOUD
    }

    public enum ConnectionState {
        UNKNOWN,
        ONLINE,
        OFFLINE
    }

    public enum SwitchState {
        ON,
        OFF,
        UNKNOWN
    }

    /**
     * 单个传感器读数。云端值无效或缺失时返回不含值的读数，由界面显示占位符。
     */
    public static final class Reading {

        private static final int MAX_VALUE_LENGTH = 32;
        private static final int MAX_UNIT_LENGTH = 16;
        private static final Reading EMPTY = new Reading(null, null);

        @Nullable
        private final String value;
        @Nullable
        private final String unit;

        private Reading(@Nullable String value, @Nullable String unit) {
            this.value = value;
            this.unit = unit;
        }

        @NonNull
        public static Reading empty() {
            return EMPTY;
        }

        /**
         * 创建温湿度、光照等数值读数；空值、非数字、NaN 或 Infinity 均视为无效。
         */
        @NonNull
        public static Reading fromNumeric(
                @Nullable String rawValue,
                @Nullable String rawUnit
        ) {
            String value = sanitizeValue(rawValue);
            if (value == null || !isFiniteDecimal(value)) {
                return EMPTY;
            }
            return new Reading(value, sanitizeUnit(rawUnit));
        }

        /**
         * 创建风扇、灯光等开关读数；无法识别的状态不向界面输出猜测值。
         */
        @NonNull
        public static Reading fromSwitch(
                @Nullable String rawValue,
                @Nullable String rawUnit
        ) {
            String value = sanitizeValue(rawValue);
            if (value == null || parseSwitch(value) == SwitchState.UNKNOWN) {
                return EMPTY;
            }
            return new Reading(value, sanitizeUnit(rawUnit));
        }

        @Nullable
        public String getValue() {
            return value;
        }

        @Nullable
        public String getUnit() {
            return unit;
        }

        public boolean hasValue() {
            return value != null;
        }

        @NonNull
        public SwitchState toSwitchState() {
            return parseSwitch(value);
        }

        private static boolean isFiniteDecimal(@NonNull String value) {
            try {
                new BigDecimal(value);
                return true;
            } catch (NumberFormatException ignored) {
                return false;
            }
        }

        @Nullable
        private static String sanitizeValue(@Nullable String rawValue) {
            if (rawValue == null) {
                return null;
            }
            String value = rawValue.trim();
            if (value.isEmpty() || value.length() > MAX_VALUE_LENGTH) {
                return null;
            }
            for (int index = 0; index < value.length(); index++) {
                if (Character.isISOControl(value.charAt(index))) {
                    return null;
                }
            }
            return value;
        }

        @Nullable
        private static String sanitizeUnit(@Nullable String rawUnit) {
            if (rawUnit == null) {
                return null;
            }
            StringBuilder builder = new StringBuilder(rawUnit.length());
            for (int index = 0; index < rawUnit.length(); index++) {
                char character = rawUnit.charAt(index);
                builder.append(Character.isISOControl(character) ? ' ' : character);
            }
            String unit = builder.toString().trim();
            if (unit.isEmpty()) {
                return null;
            }
            if (unit.length() > MAX_UNIT_LENGTH) {
                unit = unit.substring(0, MAX_UNIT_LENGTH).trim();
            }
            return unit.isEmpty() ? null : unit;
        }
    }

    @NonNull
    private final LoadState loadState;
    @NonNull
    private final ErrorReason errorReason;
    @NonNull
    private final ConnectionState connectionState;
    @NonNull
    private final Reading temperature;
    @NonNull
    private final Reading humidity;
    @NonNull
    private final Reading light;
    @NonNull
    private final Reading fan;
    @NonNull
    private final Reading lamp;
    private final long updatedAtMillis;

    private DormitorySensorSnapshot(
            @NonNull LoadState loadState,
            @NonNull ErrorReason errorReason,
            @NonNull ConnectionState connectionState,
            @NonNull Reading temperature,
            @NonNull Reading humidity,
            @NonNull Reading light,
            @NonNull Reading fan,
            @NonNull Reading lamp,
            long updatedAtMillis
    ) {
        this.loadState = loadState;
        this.errorReason = errorReason;
        this.connectionState = connectionState;
        this.temperature = temperature;
        this.humidity = humidity;
        this.light = light;
        this.fan = fan;
        this.lamp = lamp;
        this.updatedAtMillis = Math.max(0L, updatedAtMillis);
    }

    @NonNull
    public static DormitorySensorSnapshot loading() {
        return new DormitorySensorSnapshot(
                LoadState.LOADING,
                ErrorReason.NONE,
                ConnectionState.UNKNOWN,
                Reading.empty(),
                Reading.empty(),
                Reading.empty(),
                Reading.empty(),
                Reading.empty(),
                0L
        );
    }

    @NonNull
    public static DormitorySensorSnapshot success(
            @NonNull Reading temperature,
            @NonNull Reading humidity,
            @NonNull Reading light,
            @NonNull Reading fan,
            @NonNull Reading lamp,
            long updatedAtMillis
    ) {
        return success(
                temperature,
                humidity,
                light,
                fan,
                lamp,
                ConnectionState.UNKNOWN,
                updatedAtMillis
        );
    }

    @NonNull
    public static DormitorySensorSnapshot success(
            @NonNull Reading temperature,
            @NonNull Reading humidity,
            @NonNull Reading light,
            @NonNull Reading fan,
            @NonNull Reading lamp,
            @NonNull ConnectionState connectionState,
            long updatedAtMillis
    ) {
        return new DormitorySensorSnapshot(
                LoadState.SUCCESS,
                ErrorReason.NONE,
                connectionState,
                temperature,
                humidity,
                light,
                fan,
                lamp,
                updatedAtMillis
        );
    }

    /**
     * 刷新失败时保留最近一次成功读数，避免把旧数据伪装成新数据。
     */
    @NonNull
    public static DormitorySensorSnapshot error(
            @Nullable DormitorySensorSnapshot previous,
            @NonNull ErrorReason reason
    ) {
        DormitorySensorSnapshot base = previous == null ? loading() : previous;
        ErrorReason safeReason = reason == ErrorReason.NONE ? ErrorReason.CLOUD : reason;
        return new DormitorySensorSnapshot(
                LoadState.ERROR,
                safeReason,
                ConnectionState.UNKNOWN,
                base.temperature,
                base.humidity,
                base.light,
                base.fan,
                base.lamp,
                base.updatedAtMillis
        );
    }

    @NonNull
    public static SwitchState parseSwitch(@Nullable String rawValue) {
        if (rawValue == null) {
            return SwitchState.UNKNOWN;
        }
        String value = rawValue.trim();
        if (value.isEmpty() || value.length() > 32) {
            return SwitchState.UNKNOWN;
        }
        try {
            BigDecimal numericValue = new BigDecimal(value);
            if (numericValue.compareTo(BigDecimal.ZERO) == 0) {
                return SwitchState.OFF;
            }
            if (numericValue.compareTo(BigDecimal.ONE) == 0) {
                return SwitchState.ON;
            }
            return SwitchState.UNKNOWN;
        } catch (NumberFormatException ignored) {
            String normalized = value.toLowerCase(Locale.ROOT);
            if ("true".equals(normalized)
                    || "on".equals(normalized)
                    || "open".equals(normalized)
                    || "opened".equals(normalized)
                    || "开启".equals(normalized)
                    || "开".equals(normalized)) {
                return SwitchState.ON;
            }
            if ("false".equals(normalized)
                    || "off".equals(normalized)
                    || "close".equals(normalized)
                    || "closed".equals(normalized)
                    || "关闭".equals(normalized)
                    || "关".equals(normalized)) {
                return SwitchState.OFF;
            }
            return SwitchState.UNKNOWN;
        }
    }

    @NonNull
    public LoadState getLoadState() {
        return loadState;
    }

    @NonNull
    public ErrorReason getErrorReason() {
        return errorReason;
    }

    @NonNull
    public ConnectionState getConnectionState() {
        return connectionState;
    }

    @NonNull
    public Reading getTemperature() {
        return temperature;
    }

    @NonNull
    public Reading getHumidity() {
        return humidity;
    }

    @NonNull
    public Reading getLight() {
        return light;
    }

    @NonNull
    public Reading getFan() {
        return fan;
    }

    @NonNull
    public Reading getLamp() {
        return lamp;
    }

    @NonNull
    public SwitchState getFanState() {
        return fan.toSwitchState();
    }

    @NonNull
    public SwitchState getLampState() {
        return lamp.toSwitchState();
    }

    /**
     * 只有最近一次轮询成功、设备明确在线且读数可识别时，才允许下发控制指令。
     */
    public boolean canControlFan() {
        return canControl(getFanState());
    }

    public boolean canControlLamp() {
        return canControl(getLampState());
    }

    private boolean canControl(@NonNull SwitchState switchState) {
        return loadState == LoadState.SUCCESS
                && connectionState == ConnectionState.ONLINE
                && switchState != SwitchState.UNKNOWN;
    }

    public long getUpdatedAtMillis() {
        return updatedAtMillis;
    }

    public boolean hasData() {
        return updatedAtMillis > 0L
                && (temperature.hasValue()
                || humidity.hasValue()
                || light.hasValue()
                || fan.hasValue()
                || lamp.hasValue());
    }
}
