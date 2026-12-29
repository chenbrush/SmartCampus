package com.chenbrush.smartcampus.network;

import androidx.annotation.NonNull;

import com.chenbrush.smartcampus.model.CZZYRankRecord;

import java.util.Collections;
import java.util.List;

import cn.bmob.v3.BmobQuery;
import cn.bmob.v3.exception.BmobException;
import cn.bmob.v3.listener.FindListener;

/**
 * 班级步数排行榜的 Bmob 查询封装。
 */
public final class RankRepository {

    public static final int TOP_RANK_LIMIT = 20;

    public interface Callback {
        void onSuccess(@NonNull List<CZZYRankRecord> records);

        void onError(@NonNull BmobException error);
    }

    public void queryTopRankings(
            @NonNull String className,
            @NonNull String date,
            @NonNull Callback callback
    ) {
        BmobQuery<CZZYRankRecord> query = new BmobQuery<>();
        query.addWhereEqualTo(CZZYRankRecord.FIELD_CLASS_NAME, className);
        query.addWhereEqualTo(CZZYRankRecord.FIELD_DATE, date);
        query.order("-" + CZZYRankRecord.FIELD_STEPS);
        query.setLimit(TOP_RANK_LIMIT);

        query.findObjects(new FindListener<CZZYRankRecord>() {
            @Override
            public void done(List<CZZYRankRecord> records, BmobException error) {
                if (error != null) {
                    callback.onError(error);
                    return;
                }
                callback.onSuccess(records == null
                        ? Collections.emptyList()
                        : records);
            }
        });
    }
}
