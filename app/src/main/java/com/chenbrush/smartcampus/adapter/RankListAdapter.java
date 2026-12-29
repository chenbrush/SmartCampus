package com.chenbrush.smartcampus.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.model.CZZYRankRecord;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Objects;

/**
 * 排行榜条目 Adapter，按步数降序展示名次并高亮本人。
 */
public final class RankListAdapter
        extends ListAdapter<CZZYRankRecord, RankListAdapter.RankViewHolder> {

    private static final DiffUtil.ItemCallback<CZZYRankRecord> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<CZZYRankRecord>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull CZZYRankRecord oldItem,
                        @NonNull CZZYRankRecord newItem
                ) {
                    return Objects.equals(oldItem.getStudentId(), newItem.getStudentId())
                            && Objects.equals(oldItem.getDate(), newItem.getDate());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull CZZYRankRecord oldItem,
                        @NonNull CZZYRankRecord newItem
                ) {
                    return Objects.equals(oldItem.getNickName(), newItem.getNickName())
                            && Objects.equals(oldItem.getClassName(), newItem.getClassName())
                            && Objects.equals(oldItem.getSteps(), newItem.getSteps());
                }
            };

    @Nullable
    private final String selfStudentId;

    public RankListAdapter(@Nullable String selfStudentId) {
        super(DIFF_CALLBACK);
        this.selfStudentId = selfStudentId;
    }

    @NonNull
    @Override
    public RankViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        return new RankViewHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_rank, parent, false));
    }

    @Override
    public void onBindViewHolder(
            @NonNull RankViewHolder holder,
            int position
    ) {
        CZZYRankRecord record = getItem(position);
        boolean isSelf = !TextUtils.isEmpty(selfStudentId)
                && Objects.equals(selfStudentId, record.getStudentId());
        holder.bind(record, position + 1, isSelf);
    }

    static final class RankViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView card;
        private final TextView positionView;
        private final TextView nickNameView;
        private final TextView classNameView;
        private final Chip selfChip;
        private final TextView stepsView;

        RankViewHolder(@NonNull android.view.View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_rank_item);
            positionView = itemView.findViewById(R.id.tv_rank_position);
            nickNameView = itemView.findViewById(R.id.tv_rank_nickname);
            classNameView = itemView.findViewById(R.id.tv_rank_class);
            selfChip = itemView.findViewById(R.id.chip_rank_self);
            stepsView = itemView.findViewById(R.id.tv_rank_steps);
        }

        void bind(
                @NonNull CZZYRankRecord record,
                int displayPosition,
                boolean isSelf
        ) {
            positionView.setText(String.valueOf(displayPosition));

            String nickName = record.getNickName();
            if (TextUtils.isEmpty(nickName)) {
                nickName = TextUtils.isEmpty(record.getStudentId())
                        ? itemView.getContext().getString(R.string.rank_unknown_nickname)
                        : record.getStudentId();
            }
            nickNameView.setText(nickName);
            classNameView.setText(TextUtils.isEmpty(record.getClassName())
                    ? ""
                    : record.getClassName());

            int steps = record.getSteps() == null ? 0 : record.getSteps();
            stepsView.setText(NumberFormat.getIntegerInstance(Locale.getDefault())
                    .format(Math.max(0, steps)));

            selfChip.setVisibility(isSelf ? android.view.View.VISIBLE : android.view.View.GONE);

            if (isSelf) {
                card.setStrokeWidth(Math.round(
                        itemView.getResources()
                                .getDimension(R.dimen.rank_self_stroke_width)));
                card.setStrokeColor(MaterialColors.getColor(
                        card,
                        androidx.appcompat.R.attr.colorPrimary));
            } else {
                card.setStrokeWidth(0);
                card.setStrokeColor(0);
            }
        }
    }
}
