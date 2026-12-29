package com.chenbrush.smartcampus.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.chenbrush.smartcampus.BuildConfig;
import com.chenbrush.smartcampus.model.DormitorySensorSnapshot;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * NLE 云平台寝室传感器与设备控制的唯一数据源。
 *
 * <p>仅在有活跃 {@link LiveData} 观察者时轮询：首次立即请求，之后传感器与设备在线状态
 * 每 5 秒刷新一次。登录令牌只保存在内存中，所有回调统一切回主线程。控制指令只有在最近
 * 一次轮询确认设备在线且开关读数有效时才会发送；指令被接受后立即读回真实状态，失败则
 * 发布错误快照并禁用控制，避免界面把点击误报为设备已经执行。</p>
 */
public final class DormitoryCloudRepository {

    public static final long REFRESH_INTERVAL_MILLIS = 5_000L;

    public enum ControlError {
        NOT_AVAILABLE,
        IN_PROGRESS,
        CONFIGURATION,
        AUTHENTICATION,
        NETWORK,
        CLOUD
    }

    public interface ControlCallback {

        void onSuccess(boolean powerOn);

        void onFailure(@NonNull ControlError error);
    }

    private enum ControlTarget {
        FAN,
        LAMP
    }

    private static final class PendingAuthentication {

        @NonNull
        final Runnable onAuthenticated;
        @NonNull
        final java.util.function.Consumer<DormitorySensorSnapshot.ErrorReason> onFailure;

        PendingAuthentication(
                @NonNull Runnable onAuthenticated,
                @NonNull java.util.function.Consumer<DormitorySensorSnapshot.ErrorReason> onFailure
        ) {
            this.onAuthenticated = onAuthenticated;
            this.onFailure = onFailure;
        }
    }

    private static final String TAG = "DormitoryCloudRepo";
    private static final String ACCESS_TOKEN_HEADER = "AccessToken";
    private static final MediaType JSON_MEDIA_TYPE =
            MediaType.get("application/json; charset=utf-8");
    private static final int CONNECT_TIMEOUT_SECONDS = 4;
    private static final int IO_TIMEOUT_SECONDS = 4;
    private static final int CALL_TIMEOUT_SECONDS = 8;

    private static volatile DormitoryCloudRepository instance;

    private final OkHttpClient httpClient;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final DormitoryCloudPayloadParser.SensorTags sensorTags;
    private final List<PendingAuthentication> pendingAuthentications = new ArrayList<>();
    private DormitorySensorSnapshot latestSnapshot = DormitorySensorSnapshot.loading();
    private final SensorLiveData snapshots = new SensorLiveData();
    private boolean isActive;
    private boolean requestInFlight;
    private boolean refreshAfterCurrentRequest;
    private long snapshotEpoch;
    private boolean signInInFlight;
    private boolean fanControlInFlight;
    private boolean lampControlInFlight;
    @Nullable
    private String accessToken;

    private final Runnable immediateRefreshTask = () -> {
        if (isActive) {
            requestSnapshot();
        }
    };
    private final Runnable scheduledRefreshTask = () -> {
        if (!isActive) {
            return;
        }
        requestSnapshot();
        scheduleNextRefresh();
    };

    private DormitoryCloudRepository(@NonNull Context context) {
        // 单例由应用级 Context 获取，内部不保存 Activity，避免页面销毁后泄漏。
        httpClient = new OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build();
        sensorTags = new DormitoryCloudPayloadParser.SensorTags(
                BuildConfig.NLE_CLOUD_TAG_TEMP,
                BuildConfig.NLE_CLOUD_TAG_HUM,
                BuildConfig.NLE_CLOUD_TAG_LIGHT,
                BuildConfig.NLE_CLOUD_TAG_FAN,
                BuildConfig.NLE_CLOUD_TAG_LAMP
        );
    }

    @NonNull
    public static DormitoryCloudRepository getInstance(@NonNull Context context) {
        DormitoryCloudRepository current = instance;
        if (current != null) {
            return current;
        }
        synchronized (DormitoryCloudRepository.class) {
            current = instance;
            if (current == null) {
                current = new DormitoryCloudRepository(context);
                instance = current;
            }
            return current;
        }
    }

    @NonNull
    public LiveData<DormitorySensorSnapshot> getSnapshots() {
        return snapshots;
    }

    public void setFanPower(boolean powerOn, @NonNull ControlCallback callback) {
        requestControl(ControlTarget.FAN, powerOn, callback);
    }

    public void setLampPower(boolean powerOn, @NonNull ControlCallback callback) {
        requestControl(ControlTarget.LAMP, powerOn, callback);
    }

    private void start() {
        if (isActive) {
            return;
        }
        isActive = true;
        mainHandler.removeCallbacks(immediateRefreshTask);
        mainHandler.removeCallbacks(scheduledRefreshTask);
        mainHandler.post(immediateRefreshTask);
        scheduleNextRefresh();
    }

    private void stop() {
        isActive = false;
        refreshAfterCurrentRequest = false;
        mainHandler.removeCallbacks(immediateRefreshTask);
        mainHandler.removeCallbacks(scheduledRefreshTask);
    }

    private void scheduleNextRefresh() {
        mainHandler.removeCallbacks(scheduledRefreshTask);
        if (isActive) {
            mainHandler.postDelayed(scheduledRefreshTask, REFRESH_INTERVAL_MILLIS);
        }
    }

    private void requestSnapshot() {
        if (!isActive || requestInFlight) {
            return;
        }
        if (!isConfigured()) {
            publishError(DormitorySensorSnapshot.ErrorReason.CONFIGURATION);
            return;
        }

        requestInFlight = true;
        long epochAtStart = snapshotEpoch;
        withAccessToken(
                () -> fetchDeviceStatus(epochAtStart),
                reason -> handlePollFailure(epochAtStart, reason)
        );
    }

    /**
     * 轮询和控制共用一次登录过程，避免令牌过期时同时发出多个登录请求。
     */
    private void withAccessToken(
            @NonNull Runnable onAuthenticated,
            @NonNull java.util.function.Consumer<DormitorySensorSnapshot.ErrorReason> onFailure
    ) {
        if (!isBlank(accessToken)) {
            onAuthenticated.run();
            return;
        }
        pendingAuthentications.add(new PendingAuthentication(onAuthenticated, onFailure));
        startSignInIfNeeded();
    }

    private void startSignInIfNeeded() {
        if (signInInFlight
                || !isBlank(accessToken)
                || pendingAuthentications.isEmpty()) {
            return;
        }
        signInInFlight = true;

        final HttpUrl url;
        final RequestBody requestBody;
        try {
            url = baseUrl().newBuilder()
                    .addPathSegment("Users")
                    .addPathSegment("Login")
                    .build();
            JsonObject credentials = new JsonObject();
            credentials.addProperty("Account", BuildConfig.NLE_CLOUD_ACCOUNT);
            credentials.addProperty("Password", BuildConfig.NLE_CLOUD_PASSWORD);
            requestBody = RequestBody.create(credentials.toString(), JSON_MEDIA_TYPE);
        } catch (RuntimeException error) {
            signInInFlight = false;
            logFailure("create sign-in request", error);
            failPendingAuthentications(DormitorySensorSnapshot.ErrorReason.CONFIGURATION);
            return;
        }

        Request request = new Request.Builder()
                .url(url)
                .post(requestBody)
                .build();
        try {
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException error) {
                    runOnMain(() -> handleSignInNetworkFailure(error));
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) {
                    int httpCode = response.code();
                    if (!response.isSuccessful()) {
                        closeQuietly(response);
                        runOnMain(() -> handleSignInHttpFailure(httpCode));
                        return;
                    }
                    String body;
                    try (ResponseBody responseBody = response.body()) {
                        if (responseBody == null) {
                            runOnMain(() -> handleSignInParseFailure(httpCode, null));
                            return;
                        }
                        body = responseBody.string();
                    } catch (IOException error) {
                        runOnMain(() -> handleSignInNetworkFailure(error));
                        return;
                    }

                    final String token;
                    try {
                        token = DormitoryCloudPayloadParser.parseAccessToken(body);
                    } catch (RuntimeException error) {
                        runOnMain(() -> handleSignInParseFailure(httpCode, error));
                        return;
                    }
                    runOnMain(() -> handleSignInResponse(token));
                }
            });
        } catch (RuntimeException error) {
            signInInFlight = false;
            logFailure("enqueue sign-in", error);
            failPendingAuthentications(DormitorySensorSnapshot.ErrorReason.CLOUD);
        }
    }

    private void handleSignInResponse(@Nullable String token) {
        signInInFlight = false;
        if (isBlank(token)) {
            Log.w(TAG, "sign-in rejected: missing access token");
            failPendingAuthentications(DormitorySensorSnapshot.ErrorReason.AUTHENTICATION);
            return;
        }

        accessToken = token;
        List<PendingAuthentication> completed = drainPendingAuthentications();
        for (PendingAuthentication pending : completed) {
            pending.onAuthenticated.run();
        }
    }

    private void handleSignInNetworkFailure(@NonNull IOException error) {
        signInInFlight = false;
        logFailure("sign-in", error);
        failPendingAuthentications(DormitorySensorSnapshot.ErrorReason.NETWORK);
    }

    private void handleSignInHttpFailure(int httpCode) {
        signInInFlight = false;
        Log.w(TAG, "sign-in failed: http=" + httpCode);
        DormitorySensorSnapshot.ErrorReason reason =
                httpCode == 401 || httpCode == 403
                        ? DormitorySensorSnapshot.ErrorReason.AUTHENTICATION
                        : DormitorySensorSnapshot.ErrorReason.CLOUD;
        failPendingAuthentications(reason);
    }

    private void handleSignInParseFailure(int httpCode, @Nullable Throwable error) {
        signInInFlight = false;
        Log.w(
                TAG,
                "sign-in response could not be parsed: http=" + httpCode
                        + ", error=" + errorType(error)
        );
        failPendingAuthentications(DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void failPendingAuthentications(DormitorySensorSnapshot.ErrorReason reason) {
        List<PendingAuthentication> failed = drainPendingAuthentications();
        for (PendingAuthentication pending : failed) {
            pending.onFailure.accept(reason);
        }
    }

    @NonNull
    private List<PendingAuthentication> drainPendingAuthentications() {
        List<PendingAuthentication> pending = new ArrayList<>(pendingAuthentications);
        pendingAuthentications.clear();
        return pending;
    }

    private void fetchDeviceStatus(long epoch) {
        final String token = accessToken;
        if (token == null) {
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.AUTHENTICATION);
            return;
        }

        final HttpUrl url;
        try {
            url = baseUrl().newBuilder()
                    .addPathSegment("Devices")
                    .addPathSegment("Status")
                    .addQueryParameter("devIds", BuildConfig.NLE_CLOUD_DEVICE_ID.trim())
                    .build();
        } catch (RuntimeException error) {
            logFailure("create device status request", error);
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CONFIGURATION);
            return;
        }

        Request request = new Request.Builder()
                .url(url)
                .header(ACCESS_TOKEN_HEADER, token)
                .get()
                .build();
        try {
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException error) {
                    runOnMain(() -> handleStatusNetworkFailure(epoch, error));
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) {
                    int httpCode = response.code();
                    if (!response.isSuccessful()) {
                        closeQuietly(response);
                        runOnMain(() -> handleStatusHttpFailure(epoch, token, httpCode));
                        return;
                    }
                    String body;
                    try (ResponseBody responseBody = response.body()) {
                        if (responseBody == null) {
                            runOnMain(() -> handleStatusParseFailure(epoch, httpCode, null));
                            return;
                        }
                        body = responseBody.string();
                    } catch (IOException error) {
                        runOnMain(() -> handleStatusNetworkFailure(epoch, error));
                        return;
                    }

                    final DormitorySensorSnapshot.ConnectionState connectionState;
                    try {
                        connectionState = DormitoryCloudPayloadParser.parseConnectionState(
                                body,
                                BuildConfig.NLE_CLOUD_DEVICE_ID
                        );
                    } catch (RuntimeException error) {
                        runOnMain(() -> handleStatusParseFailure(epoch, httpCode, error));
                        return;
                    }
                    runOnMain(() -> handleStatusResponse(epoch, connectionState));
                }
            });
        } catch (RuntimeException error) {
            logFailure("enqueue device status query", error);
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
        }
    }

    private void handleStatusResponse(
            long epoch,
            DormitorySensorSnapshot.ConnectionState connectionState
    ) {
        if (connectionState == DormitorySensorSnapshot.ConnectionState.UNKNOWN) {
            Log.w(TAG, "device status missing or unrecognized");
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
            return;
        }
        fetchSensors(epoch, connectionState);
    }

    private void handleStatusNetworkFailure(long epoch, @NonNull IOException error) {
        logFailure("device status query", error);
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.NETWORK);
    }

    private void handleStatusHttpFailure(long epoch, @NonNull String token, int httpCode) {
        if (httpCode == 401 || httpCode == 403) {
            invalidateAccessToken(token);
        }
        Log.w(TAG, "device status query failed: http=" + httpCode);
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void handleStatusParseFailure(
            long epoch,
            int httpCode,
            @Nullable Throwable error
    ) {
        Log.w(
                TAG,
                "device status response could not be parsed: http=" + httpCode
                        + ", error=" + errorType(error)
        );
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void fetchSensors(
            long epoch,
            @NonNull DormitorySensorSnapshot.ConnectionState connectionState
    ) {
        final String token = accessToken;
        if (token == null) {
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.AUTHENTICATION);
            return;
        }

        final HttpUrl url;
        try {
            url = baseUrl().newBuilder()
                    .addPathSegment("devices")
                    .addPathSegment(BuildConfig.NLE_CLOUD_DEVICE_ID.trim())
                    .addPathSegment("Sensors")
                    .addQueryParameter("apiTags", buildApiTags())
                    .build();
        } catch (RuntimeException error) {
            logFailure("create sensor request", error);
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CONFIGURATION);
            return;
        }

        Request request = new Request.Builder()
                .url(url)
                .header(ACCESS_TOKEN_HEADER, token)
                .get()
                .build();
        try {
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException error) {
                    runOnMain(() -> handleSensorNetworkFailure(epoch, error));
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) {
                    int httpCode = response.code();
                    if (!response.isSuccessful()) {
                        closeQuietly(response);
                        runOnMain(() -> handleSensorHttpFailure(epoch, token, httpCode));
                        return;
                    }
                    String body;
                    try (ResponseBody responseBody = response.body()) {
                        if (responseBody == null) {
                            runOnMain(() -> handleSensorParseFailure(epoch, httpCode, null));
                            return;
                        }
                        body = responseBody.string();
                    } catch (IOException error) {
                        runOnMain(() -> handleSensorNetworkFailure(epoch, error));
                        return;
                    }

                    final DormitorySensorSnapshot snapshot;
                    try {
                        snapshot = DormitoryCloudPayloadParser.parseSensorSnapshot(
                                body,
                                sensorTags,
                                connectionState,
                                System.currentTimeMillis()
                        );
                    } catch (RuntimeException error) {
                        runOnMain(() -> handleSensorParseFailure(epoch, httpCode, error));
                        return;
                    }
                    if (snapshot == null) {
                        runOnMain(() -> handleSensorRejected(epoch, token, httpCode));
                    } else if (!snapshot.hasData()) {
                        runOnMain(() -> handleSensorEmptyResponse(epoch, httpCode));
                    } else {
                        runOnMain(() -> handleSensorResponse(epoch, snapshot));
                    }
                }
            });
        } catch (RuntimeException error) {
            logFailure("enqueue sensor query", error);
            handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
        }
    }

    private void handleSensorResponse(long epoch, @NonNull DormitorySensorSnapshot snapshot) {
        if (isActive && epoch == snapshotEpoch) {
            latestSnapshot = snapshot;
            snapshots.setValue(snapshot);
        }
        finishSnapshotRequest();
    }

    private void handleSensorRejected(long epoch, @NonNull String token, int httpCode) {
        invalidateAccessToken(token);
        Log.w(TAG, "sensor query rejected: http=" + httpCode);
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void handleSensorHttpFailure(long epoch, @NonNull String token, int httpCode) {
        if (httpCode == 401 || httpCode == 403) {
            invalidateAccessToken(token);
        }
        Log.w(TAG, "sensor query failed: http=" + httpCode);
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void handleSensorParseFailure(
            long epoch,
            int httpCode,
            @Nullable Throwable error
    ) {
        Log.w(
                TAG,
                "sensor response could not be parsed: http=" + httpCode
                        + ", error=" + errorType(error)
        );
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void handleSensorEmptyResponse(long epoch, int httpCode) {
        Log.w(TAG, "sensor response contained no usable readings: http=" + httpCode);
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.CLOUD);
    }

    private void handleSensorNetworkFailure(long epoch, @NonNull IOException error) {
        logFailure("sensor query", error);
        handlePollFailure(epoch, DormitorySensorSnapshot.ErrorReason.NETWORK);
    }

    private void handlePollFailure(
            long epoch,
            DormitorySensorSnapshot.ErrorReason reason
    ) {
        if (isActive && epoch == snapshotEpoch) {
            publishError(reason);
        }
        finishSnapshotRequest();
    }

    private void finishSnapshotRequest() {
        requestInFlight = false;
        if (refreshAfterCurrentRequest && isActive) {
            refreshAfterCurrentRequest = false;
            requestSnapshot();
        }
    }

    private void requestControl(
            @NonNull ControlTarget target,
            boolean powerOn,
            @NonNull ControlCallback callback
    ) {
        runOnMain(() -> startControl(target, powerOn, callback));
    }

    private void startControl(
            @NonNull ControlTarget target,
            boolean powerOn,
            @NonNull ControlCallback callback
    ) {
        if (!isConfigured()) {
            callback.onFailure(ControlError.CONFIGURATION);
            return;
        }
        if (!isActive) {
            callback.onFailure(ControlError.NOT_AVAILABLE);
            return;
        }
        if (isControlInFlight(target)) {
            callback.onFailure(ControlError.IN_PROGRESS);
            return;
        }
        boolean available = target == ControlTarget.FAN
                ? latestSnapshot.canControlFan()
                : latestSnapshot.canControlLamp();
        if (!available) {
            callback.onFailure(ControlError.NOT_AVAILABLE);
            return;
        }

        setControlInFlight(target, true);
        withAccessToken(
                () -> sendControlCommand(target, powerOn, callback),
                reason -> handleControlFailure(
                        target,
                        callback,
                        toControlError(reason)
                )
        );
    }

    private void sendControlCommand(
            @NonNull ControlTarget target,
            boolean powerOn,
            @NonNull ControlCallback callback
    ) {
        final String token = accessToken;
        if (token == null) {
            handleControlFailure(target, callback, ControlError.AUTHENTICATION);
            return;
        }

        final HttpUrl url;
        try {
            url = baseUrl().newBuilder()
                    .addPathSegment("Cmds")
                    .addQueryParameter("deviceId", BuildConfig.NLE_CLOUD_DEVICE_ID.trim())
                    .addQueryParameter("apiTag", controlTag(target))
                    .build();
        } catch (RuntimeException error) {
            logFailure("create control request", error);
            handleControlFailure(target, callback, ControlError.CONFIGURATION);
            return;
        }

        RequestBody body = RequestBody.create(powerOn ? "1" : "0", JSON_MEDIA_TYPE);
        Request request = new Request.Builder()
                .url(url)
                .header(ACCESS_TOKEN_HEADER, token)
                .post(body)
                .build();
        try {
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException error) {
                    runOnMain(() -> handleControlNetworkFailure(target, callback, error));
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) {
                    int httpCode = response.code();
                    if (!response.isSuccessful()) {
                        closeQuietly(response);
                        runOnMain(() -> handleControlHttpFailure(
                                target,
                                token,
                                httpCode,
                                callback
                        ));
                        return;
                    }
                    String responseBodyText;
                    try (ResponseBody responseBody = response.body()) {
                        if (responseBody == null) {
                            runOnMain(() -> handleControlParseFailure(
                                    target,
                                    httpCode,
                                    null,
                                    callback
                            ));
                            return;
                        }
                        responseBodyText = responseBody.string();
                    } catch (IOException error) {
                        runOnMain(() -> handleControlNetworkFailure(
                                target,
                                callback,
                                error
                        ));
                        return;
                    }

                    final boolean accepted;
                    try {
                        accepted = DormitoryCloudPayloadParser.parseControlAccepted(
                                responseBodyText
                        );
                    } catch (RuntimeException error) {
                        runOnMain(() -> handleControlParseFailure(
                                target,
                                httpCode,
                                error,
                                callback
                        ));
                        return;
                    }
                    runOnMain(() -> handleControlResponse(
                            target,
                            powerOn,
                            accepted,
                            token,
                            callback
                    ));
                }
            });
        } catch (RuntimeException error) {
            logFailure("enqueue control command", error);
            handleControlFailure(target, callback, ControlError.CLOUD);
        }
    }

    private void handleControlResponse(
            @NonNull ControlTarget target,
            boolean powerOn,
            boolean accepted,
            @NonNull String token,
            @NonNull ControlCallback callback
    ) {
        if (!accepted) {
            invalidateAccessToken(token);
            handleControlFailure(target, callback, ControlError.CLOUD);
            return;
        }

        setControlInFlight(target, false);
        // 当前轮询可能是在指令之前发起的，作废它并强制重新读取真实设备状态。
        snapshotEpoch++;
        callback.onSuccess(powerOn);
        if (isActive) {
            refreshAfterCurrentRequest = true;
            if (!requestInFlight) {
                refreshAfterCurrentRequest = false;
                requestSnapshot();
            }
        }
    }

    private void handleControlNetworkFailure(
            @NonNull ControlTarget target,
            @NonNull ControlCallback callback,
            @NonNull IOException error
    ) {
        logFailure("control command", error);
        handleControlFailure(target, callback, ControlError.NETWORK);
    }

    private void handleControlHttpFailure(
            @NonNull ControlTarget target,
            @NonNull String token,
            int httpCode,
            @NonNull ControlCallback callback
    ) {
        if (httpCode == 401 || httpCode == 403) {
            invalidateAccessToken(token);
        }
        Log.w(TAG, "control command failed: http=" + httpCode);
        ControlError error = httpCode == 401 || httpCode == 403
                ? ControlError.AUTHENTICATION
                : ControlError.CLOUD;
        handleControlFailure(target, callback, error);
    }

    private void handleControlParseFailure(
            @NonNull ControlTarget target,
            int httpCode,
            @Nullable Throwable error,
            @NonNull ControlCallback callback
    ) {
        Log.w(
                TAG,
                "control response could not be parsed: http=" + httpCode
                        + ", error=" + errorType(error)
        );
        handleControlFailure(target, callback, ControlError.CLOUD);
    }

    private void handleControlFailure(
            @NonNull ControlTarget target,
            @NonNull ControlCallback callback,
            @NonNull ControlError error
    ) {
        setControlInFlight(target, false);
        if (isActive) {
            DormitorySensorSnapshot.ErrorReason pollReason = toPollError(error);
            if (pollReason != DormitorySensorSnapshot.ErrorReason.NONE) {
                publishError(pollReason);
            }
        }
        callback.onFailure(error);
    }

    private boolean isControlInFlight(@NonNull ControlTarget target) {
        return target == ControlTarget.FAN ? fanControlInFlight : lampControlInFlight;
    }

    private void setControlInFlight(@NonNull ControlTarget target, boolean inFlight) {
        if (target == ControlTarget.FAN) {
            fanControlInFlight = inFlight;
        } else {
            lampControlInFlight = inFlight;
        }
    }

    @NonNull
    private static String controlTag(@NonNull ControlTarget target) {
        String rawTag = target == ControlTarget.FAN
                ? BuildConfig.NLE_CLOUD_TAG_FAN
                : BuildConfig.NLE_CLOUD_TAG_LAMP;
        return rawTag.trim();
    }

    @NonNull
    private static ControlError toControlError(
            @NonNull DormitorySensorSnapshot.ErrorReason reason
    ) {
        switch (reason) {
            case CONFIGURATION:
                return ControlError.CONFIGURATION;
            case AUTHENTICATION:
                return ControlError.AUTHENTICATION;
            case NETWORK:
                return ControlError.NETWORK;
            case CLOUD:
                return ControlError.CLOUD;
            case NONE:
            default:
                return ControlError.CLOUD;
        }
    }

    @NonNull
    private static DormitorySensorSnapshot.ErrorReason toPollError(
            @NonNull ControlError error
    ) {
        switch (error) {
            case CONFIGURATION:
                return DormitorySensorSnapshot.ErrorReason.CONFIGURATION;
            case AUTHENTICATION:
                return DormitorySensorSnapshot.ErrorReason.AUTHENTICATION;
            case NETWORK:
                return DormitorySensorSnapshot.ErrorReason.NETWORK;
            case CLOUD:
                return DormitorySensorSnapshot.ErrorReason.CLOUD;
            case NOT_AVAILABLE:
            case IN_PROGRESS:
            default:
                return DormitorySensorSnapshot.ErrorReason.NONE;
        }
    }

    private void publishError(DormitorySensorSnapshot.ErrorReason reason) {
        latestSnapshot = DormitorySensorSnapshot.error(latestSnapshot, reason);
        snapshots.setValue(latestSnapshot);
    }

    private void invalidateAccessToken(@NonNull String usedToken) {
        if (usedToken.equals(accessToken)) {
            accessToken = null;
        }
    }

    private static boolean isConfigured() {
        return !isBlank(BuildConfig.NLE_CLOUD_ACCOUNT)
                && !isBlank(BuildConfig.NLE_CLOUD_PASSWORD)
                && !isBlank(BuildConfig.NLE_CLOUD_DEVICE_ID)
                && !isBlank(BuildConfig.NLE_CLOUD_TAG_TEMP)
                && !isBlank(BuildConfig.NLE_CLOUD_TAG_HUM)
                && !isBlank(BuildConfig.NLE_CLOUD_TAG_LIGHT)
                && !isBlank(BuildConfig.NLE_CLOUD_TAG_FAN)
                && !isBlank(BuildConfig.NLE_CLOUD_TAG_LAMP)
                && isHttpsUrl(BuildConfig.NLE_CLOUD_BASE_URL);
    }

    private static boolean isHttpsUrl(@Nullable String rawUrl) {
        if (rawUrl == null) {
            return false;
        }
        String normalized = rawUrl.trim().toLowerCase(Locale.ROOT);
        return normalized.startsWith("https://") && normalized.length() > "https://".length();
    }

    @NonNull
    private static HttpUrl baseUrl() {
        String baseUrl = BuildConfig.NLE_CLOUD_BASE_URL.trim();
        return HttpUrl.get(baseUrl.endsWith("/") ? baseUrl : baseUrl + "/");
    }

    @NonNull
    private static String buildApiTags() {
        Set<String> tags = new LinkedHashSet<>();
        addTag(tags, BuildConfig.NLE_CLOUD_TAG_TEMP);
        addTag(tags, BuildConfig.NLE_CLOUD_TAG_HUM);
        addTag(tags, BuildConfig.NLE_CLOUD_TAG_LIGHT);
        addTag(tags, BuildConfig.NLE_CLOUD_TAG_FAN);
        addTag(tags, BuildConfig.NLE_CLOUD_TAG_LAMP);
        return String.join(",", tags);
    }

    private static void addTag(Set<String> tags, @Nullable String rawTag) {
        if (!isBlank(rawTag)) {
            tags.add(rawTag.trim());
        }
    }

    private void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            mainHandler.post(action);
        }
    }

    private static void closeQuietly(Response response) {
        ResponseBody body = response.body();
        if (body != null) {
            body.close();
        }
    }

    private static String errorType(@Nullable Throwable throwable) {
        return throwable == null ? "none" : throwable.getClass().getSimpleName();
    }

    private static void logFailure(String phase, @Nullable Throwable throwable) {
        Log.w(TAG, phase + " failed: " + errorType(throwable));
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private final class SensorLiveData extends MutableLiveData<DormitorySensorSnapshot> {

        private SensorLiveData() {
            super(latestSnapshot);
        }

        @Override
        protected void onActive() {
            start();
        }

        @Override
        protected void onInactive() {
            stop();
        }
    }
}
