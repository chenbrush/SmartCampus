package com.chenbrush.smartcampus.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.R;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Reusable adapter for Material 3 expressive segmented-list rows.
 * Business pages map their own data to {@link Item}; this class does not own domain data.
 */
public final class SegmentedListAdapter
        extends RecyclerView.Adapter<SegmentedListAdapter.ItemViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(@NonNull Item item, int position);
    }

    public interface OnItemCountChangedListener {
        void onItemCountChanged(int itemCount);
    }

    public static final class Item {
        private final long id;
        @NonNull
        private final String title;
        @Nullable
        private final String supportingText;
        @DrawableRes
        private final int leadingIconRes;
        @DrawableRes
        private final int trailingIconRes;

        public Item(
                long id,
                @NonNull String title,
                @Nullable String supportingText,
                @DrawableRes int leadingIconRes,
                @DrawableRes int trailingIconRes
        ) {
            if (title.trim().isEmpty()) {
                throw new IllegalArgumentException("Title must not be blank");
            }
            this.id = id;
            this.title = title;
            this.supportingText = supportingText;
            this.leadingIconRes = leadingIconRes;
            this.trailingIconRes = trailingIconRes;
        }

        public long getId() {
            return id;
        }

        @NonNull
        public String getTitle() {
            return title;
        }

        @Nullable
        public String getSupportingText() {
            return supportingText;
        }

        public int getLeadingIconRes() {
            return leadingIconRes;
        }

        public int getTrailingIconRes() {
            return trailingIconRes;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Item)) {
                return false;
            }
            Item item = (Item) other;
            return id == item.id
                    && leadingIconRes == item.leadingIconRes
                    && trailingIconRes == item.trailingIconRes
                    && title.equals(item.title)
                    && Objects.equals(supportingText, item.supportingText);
        }

        @Override
        public int hashCode() {
            return Objects.hash(
                    id,
                    title,
                    supportingText,
                    leadingIconRes,
                    trailingIconRes
            );
        }
    }

    private final List<Item> items = new ArrayList<>();
    @Nullable
    private OnItemClickListener onItemClickListener;
    @Nullable
    private OnItemCountChangedListener onItemCountChangedListener;

    public SegmentedListAdapter() {
        setHasStableIds(true);
    }

    public void submitItems(@Nullable List<Item> newItems) {
        List<Item> safeItems = new ArrayList<>();
        if (newItems != null) {
            for (Item item : newItems) {
                if (item == null) {
                    throw new IllegalArgumentException("Segmented-list items must not be null");
                }
                safeItems.add(item);
            }
        }

        int previousCount = items.size();
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return items.size();
            }

            @Override
            public int getNewListSize() {
                return safeItems.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return items.get(oldItemPosition).id == safeItems.get(newItemPosition).id;
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return items.get(oldItemPosition).equals(safeItems.get(newItemPosition));
            }
        });

        items.clear();
        items.addAll(safeItems);
        diffResult.dispatchUpdatesTo(this);

        if (onItemCountChangedListener != null
                && previousCount != items.size()) {
            onItemCountChangedListener.onItemCountChanged(items.size());
        }
    }

    public void setOnItemClickListener(@Nullable OnItemClickListener listener) {
        if (onItemClickListener == listener) {
            return;
        }
        onItemClickListener = listener;
        if (!items.isEmpty()) {
            notifyItemRangeChanged(0, items.size());
        }
    }

    public void setOnItemCountChangedListener(
            @Nullable OnItemCountChangedListener listener
    ) {
        onItemCountChangedListener = listener;
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id;
    }

    @NonNull
    @Override
    public ItemViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_segmented_list, parent, false);
        return new ItemViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ItemViewHolder holder,
            int position
    ) {
        Item item = items.get(position);
        holder.title.setText(item.title);
        setOptionalText(holder.supportingText, item.supportingText);
        setOptionalIcon(holder.leadingIcon, item.leadingIconRes);
        setOptionalIcon(holder.trailingIcon, item.trailingIconRes);
        SegmentedListItemStyler.apply(holder.card, position, getItemCount());

        OnItemClickListener listener = onItemClickListener;
        if (listener == null) {
            holder.card.setOnClickListener(null);
            return;
        }

        holder.card.setOnClickListener(view -> {
            int bindingPosition = holder.getBindingAdapterPosition();
            if (bindingPosition == RecyclerView.NO_POSITION
                    || bindingPosition >= items.size()) {
                return;
            }
            listener.onItemClick(items.get(bindingPosition), bindingPosition);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static void setOptionalText(
            @NonNull TextView textView,
            @Nullable String text
    ) {
        if (TextUtils.isEmpty(text)) {
            textView.setText(null);
            textView.setVisibility(View.GONE);
            return;
        }
        textView.setText(text);
        textView.setVisibility(View.VISIBLE);
    }

    private static void setOptionalIcon(
            @NonNull ImageView imageView,
            @DrawableRes int iconRes
    ) {
        if (iconRes == 0) {
            imageView.setImageDrawable(null);
            imageView.setVisibility(View.GONE);
            return;
        }
        imageView.setImageResource(iconRes);
        imageView.setVisibility(View.VISIBLE);
    }

    static final class ItemViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCardView card;
        private final ImageView leadingIcon;
        private final TextView title;
        private final TextView supportingText;
        private final ImageView trailingIcon;

        ItemViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_segmented_list_item);
            leadingIcon = itemView.findViewById(R.id.iv_segmented_leading);
            title = itemView.findViewById(R.id.tv_segmented_title);
            supportingText = itemView.findViewById(R.id.tv_segmented_supporting);
            trailingIcon = itemView.findViewById(R.id.iv_segmented_trailing);
        }
    }
}
