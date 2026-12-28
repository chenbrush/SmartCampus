package com.chenbrush.smartcampus.adapter;

import android.content.res.Resources;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

import com.chenbrush.smartcampus.R;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.ShapeAppearanceModel;

/**
 * Applies the Material 3 expressive segmented-list shape rules to a card item.
 */
public final class SegmentedListItemStyler {

    private SegmentedListItemStyler() {
    }

    public static void apply(
            @NonNull MaterialCardView cardView,
            int position,
            int itemCount
    ) {
        if (itemCount <= 0 || position < 0 || position >= itemCount) {
            throw new IllegalArgumentException("Invalid segmented-list position");
        }

        Resources resources = cardView.getResources();
        float outerCornerSize =
                resources.getDimension(R.dimen.segmented_list_outer_corner);
        float innerCornerSize =
                resources.getDimension(R.dimen.segmented_list_inner_corner);
        float topCornerSize = position == 0 ? outerCornerSize : innerCornerSize;
        float bottomCornerSize =
                position == itemCount - 1 ? outerCornerSize : innerCornerSize;

        ShapeAppearanceModel shapeAppearance = ShapeAppearanceModel.builder()
                .setTopLeftCorner(CornerFamily.ROUNDED, topCornerSize)
                .setTopRightCorner(CornerFamily.ROUNDED, topCornerSize)
                .setBottomRightCorner(CornerFamily.ROUNDED, bottomCornerSize)
                .setBottomLeftCorner(CornerFamily.ROUNDED, bottomCornerSize)
                .build();
        cardView.setShapeAppearanceModel(shapeAppearance);

        ViewGroup.LayoutParams layoutParams = cardView.getLayoutParams();
        if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams marginLayoutParams =
                    (ViewGroup.MarginLayoutParams) layoutParams;
            int gap = resources.getDimensionPixelSize(R.dimen.segmented_list_item_gap);
            if (marginLayoutParams.bottomMargin != gap) {
                marginLayoutParams.bottomMargin = gap;
                cardView.setLayoutParams(marginLayoutParams);
            }
        }
    }
}
