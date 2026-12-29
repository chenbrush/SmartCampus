package com.chenbrush.smartcampus.network;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.chenbrush.smartcampus.model.CZZYRankRecord;
import com.chenbrush.smartcampus.model.RankingSummary;
import com.chenbrush.smartcampus.util.DateUtil;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import cn.bmob.v3.BmobQuery;
import cn.bmob.v3.exception.BmobException;
import cn.bmob.v3.http.BmobClient;

/**
 * 班级步数排行榜的 Bmob 上报与查询封装。
 *
 * <p>Bmob 4.2.5 的异步 Rx 回调在目标运行环境下存在不回调的问题，因此这里改用 SDK
 * 公开的同步接口，并固定在工作线程串行执行；所有结果统一切回主线程后再通知调用方。</p>
 */
public final class RankRepository {

    public static final int TOP_RANK_LIMIT = 20;

    private static final String TAG = "RankRepository";
    private static final int SUMMARY_PAGE_SIZE = 100;
    private static final int ERROR_INVALID_RECORD = 9001;
    private static final int ERROR_UNKNOWN = 9015;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final ExecutorService CLOUD_EXECUTOR =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "rank-cloud-sync");
                thread.setDaemon(true);
                return thread;
            });
    private static final AtomicBoolean SDK_READY = new AtomicBoolean(false);

    public interface Callback {
        void onSuccess(@NonNull List<CZZYRankRecord> records);

        void onError(@NonNull BmobException error);
    }

    public interface UpsertCallback {
        void onSuccess();

        void onError(@NonNull BmobException error);
    }

    public interface SummaryCallback {
        void onSuccess(@NonNull RankingSummary summary);

        void onError(@NonNull BmobException error);
    }

    /**
     * 上报当前用户今日步数，成功后读取包含完整排名的云端摘要。
     */
    public void syncRanking(
            @NonNull CZZYRankRecord record,
            @NonNull SummaryCallback callback
    ) {
        if (!isValidForUpload(record)) {
            callback.onError(new BmobException(ERROR_INVALID_RECORD, "Invalid ranking record"));
            return;
        }
        CZZYRankRecord uploadRecord = copyForUpload(record);
        CLOUD_EXECUTOR.execute(() -> {
            try {
                ensureSdkReady();
                upsertRankingSync(uploadRecord);
                RankingSummary summary = querySummarySync(
                        uploadRecord.getClassName(),
                        uploadRecord.getDate(),
                        uploadRecord.getSteps()
                );
                MAIN_HANDLER.post(() -> callback.onSuccess(summary));
            } catch (Throwable throwable) {
                BmobException error = toBmobException(throwable);
                logFailure("syncRanking", error);
                MAIN_HANDLER.post(() -> callback.onError(error));
            }
        });
    }

    /**
     * 按 {@code studentId + date} 查询，存在则更新，不存在才新增。
     */
    public void upsertRanking(
            @NonNull CZZYRankRecord record,
            @NonNull UpsertCallback callback
    ) {
        if (!isValidForUpload(record)) {
            callback.onError(new BmobException(ERROR_INVALID_RECORD, "Invalid ranking record"));
            return;
        }
        CZZYRankRecord uploadRecord = copyForUpload(record);
        CLOUD_EXECUTOR.execute(() -> {
            try {
                ensureSdkReady();
                upsertRankingSync(uploadRecord);
                MAIN_HANDLER.post(callback::onSuccess);
            } catch (Throwable throwable) {
                BmobException error = toBmobException(throwable);
                logFailure("upsertRanking", error);
                MAIN_HANDLER.post(() -> callback.onError(error));
            }
        });
    }

    /**
     * 读取榜首步数、严格高于本人步数的记录数，以及紧邻上一位的步数。
     */
    public void querySummary(
            @NonNull String className,
            @NonNull String date,
            int ownSteps,
            @NonNull SummaryCallback callback
    ) {
        if (isBlank(className) || !DateUtil.isValidDate(date) || ownSteps < 0) {
            callback.onError(new BmobException(ERROR_INVALID_RECORD, "Invalid summary query"));
            return;
        }
        CLOUD_EXECUTOR.execute(() -> {
            try {
                ensureSdkReady();
                RankingSummary summary = querySummarySync(className, date, ownSteps);
                MAIN_HANDLER.post(() -> callback.onSuccess(summary));
            } catch (Throwable throwable) {
                BmobException error = toBmobException(throwable);
                logFailure("querySummary", error);
                MAIN_HANDLER.post(() -> callback.onError(error));
            }
        });
    }

    public void queryTopRankings(
            @NonNull String className,
            @NonNull String date,
            @NonNull Callback callback
    ) {
        if (isBlank(className) || !DateUtil.isValidDate(date)) {
            callback.onError(new BmobException(ERROR_INVALID_RECORD, "Invalid ranking query"));
            return;
        }
        CLOUD_EXECUTOR.execute(() -> {
            try {
                ensureSdkReady();
                BmobQuery<CZZYRankRecord> query = new BmobQuery<>();
                query.addWhereEqualTo(CZZYRankRecord.FIELD_CLASS_NAME, className);
                query.addWhereEqualTo(CZZYRankRecord.FIELD_DATE, date);
                query.order("-" + CZZYRankRecord.FIELD_STEPS);
                query.setLimit(TOP_RANK_LIMIT);
                List<CZZYRankRecord> records = query.findObjectsSync(CZZYRankRecord.class);
                List<CZZYRankRecord> result = records == null
                        ? Collections.emptyList()
                        : records;
                MAIN_HANDLER.post(() -> callback.onSuccess(result));
            } catch (Throwable throwable) {
                BmobException error = toBmobException(throwable);
                logFailure("queryTopRankings", error);
                MAIN_HANDLER.post(() -> callback.onError(error));
            }
        });
    }

    /**
     * 首次云端请求前同步完成 SDK 的密钥与初始化信息拉取，避免异步初始化链路失效。
     */
    private static void ensureSdkReady() {
        if (SDK_READY.get()) {
            return;
        }
        BmobClient.getInstance().syncInitSDK();
        SDK_READY.set(true);
    }

    private static void upsertRankingSync(@NonNull CZZYRankRecord record)
            throws BmobException {
        BmobQuery<CZZYRankRecord> query = new BmobQuery<>();
        query.addWhereEqualTo(CZZYRankRecord.FIELD_STUDENT_ID, record.getStudentId());
        query.addWhereEqualTo(CZZYRankRecord.FIELD_DATE, record.getDate());
        query.setLimit(1);
        List<CZZYRankRecord> existingRecords = query.findObjectsSync(CZZYRankRecord.class);
        if (existingRecords != null && !existingRecords.isEmpty()) {
            String objectId = existingRecords.get(0).getObjectId();
            if (isBlank(objectId)) {
                throw new BmobException(ERROR_UNKNOWN, "Ranking record has no objectId");
            }
            record.setObjectId(objectId);
            record.updateSync();
        } else {
            record.saveSync();
        }
    }

    private static RankingSummary querySummarySync(
            @NonNull String className,
            @NonNull String date,
            int ownSteps
    ) throws BmobException {
        int higherRankedCount = 0;
        Integer previousSteps = null;
        Integer firstPlaceSteps = null;
        int skip = 0;

        while (true) {
            BmobQuery<CZZYRankRecord> query = createClassDateQuery(className, date);
            query.order("-" + CZZYRankRecord.FIELD_STEPS);
            query.setLimit(SUMMARY_PAGE_SIZE);
            query.setSkip(skip);
            List<CZZYRankRecord> page = query.findObjectsSync(CZZYRankRecord.class);
            if (page == null || page.isEmpty()) {
                break;
            }
            for (CZZYRankRecord item : page) {
                if (item == null || item.getSteps() == null) {
                    continue;
                }
                int steps = item.getSteps();
                if (firstPlaceSteps == null || steps > firstPlaceSteps) {
                    firstPlaceSteps = steps;
                }
                if (steps > ownSteps) {
                    higherRankedCount++;
                    if (previousSteps == null || steps < previousSteps) {
                        previousSteps = steps;
                    }
                }
            }
            if (page.size() < SUMMARY_PAGE_SIZE) {
                break;
            }
            skip += page.size();
        }

        return RankingSummary.fromCloudValues(
                higherRankedCount,
                ownSteps,
                previousSteps,
                firstPlaceSteps
        );
    }

    private static BmobQuery<CZZYRankRecord> createClassDateQuery(
            @NonNull String className,
            @NonNull String date
    ) {
        BmobQuery<CZZYRankRecord> query = new BmobQuery<>();
        query.addWhereEqualTo(CZZYRankRecord.FIELD_CLASS_NAME, className);
        query.addWhereEqualTo(CZZYRankRecord.FIELD_DATE, date);
        return query;
    }

    private static CZZYRankRecord copyForUpload(@NonNull CZZYRankRecord source) {
        CZZYRankRecord copy = new CZZYRankRecord();
        copy.setStudentId(source.getStudentId());
        copy.setNickName(source.getNickName());
        copy.setClassName(source.getClassName());
        copy.setSteps(source.getSteps());
        copy.setDate(source.getDate());
        return copy;
    }

    private static void logFailure(@NonNull String phase, @NonNull BmobException error) {
        Log.w(TAG, phase + " failed, code=" + error.getErrorCode());
    }

    private static BmobException toBmobException(@NonNull Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof BmobException) {
                return (BmobException) current;
            }
            current = current.getCause();
        }
        return new BmobException(ERROR_UNKNOWN, throwable);
    }

    private static boolean isValidForUpload(@NonNull CZZYRankRecord record) {
        return !isBlank(record.getStudentId())
                && !isBlank(record.getNickName())
                && !isBlank(record.getClassName())
                && DateUtil.isValidDate(record.getDate())
                && record.getSteps() != null
                && record.getSteps() >= 0;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
