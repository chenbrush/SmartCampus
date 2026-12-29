package com.chenbrush.smartcampus.adapter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.viewpager2.widget.ViewPager2;

import com.chenbrush.smartcampus.MainActivity;
import com.chenbrush.smartcampus.R;
import com.chenbrush.smartcampus.fragment.AccountFragment;
import com.chenbrush.smartcampus.fragment.ListFragment;
import com.chenbrush.smartcampus.pref.SessionPrefs;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.shape.CornerSize;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.ExternalResource;
import org.junit.rules.RuleChain;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class SegmentedListStyleTest {

    private final ActivityScenarioRule<MainActivity> activityRule =
            new ActivityScenarioRule<>(MainActivity.class);

    @Rule
    public final RuleChain ruleChain = RuleChain
            .outerRule(new ExternalResource() {
                @Override
                protected void before() {
                    new SessionPrefs(
                            InstrumentationRegistry.getInstrumentation().getTargetContext()
                    ).saveSession(
                            "20260001",
                            "测试用户",
                            "CZZYiot2026-2027-251",
                            System.currentTimeMillis()
                                    + SessionPrefs.SESSION_DURATION_MILLIS
                    );
                }

                @Override
                protected void after() {
                    new SessionPrefs(
                            InstrumentationRegistry.getInstrumentation().getTargetContext()
                    ).clear();
                }
            })
            .around(activityRule);

    @Test
    public void segmentedItemsUsePositionAwareShapesAndOptionalContent() {
        ActivityScenario<MainActivity> scenario = activityRule.getScenario();

        scenario.onActivity(activity -> {
            ViewPager2 pager = activity.findViewById(R.id.view);
            pager.setCurrentItem(1, false);
        });
        androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation()
                .waitForIdleSync();

        scenario.onActivity(activity -> {
            assertEquals(
                    View.GONE,
                    activity.findViewById(R.id.tv_list_empty).getVisibility()
            );
            RecyclerView recyclerView = activity.findViewById(R.id.rv_list);
            assertEquals(2, recyclerView.getAdapter().getItemCount());
            assertEquals(View.VISIBLE, recyclerView.getVisibility());

            RecyclerView.ViewHolder firstDefaultHolder =
                    recyclerView.findViewHolderForAdapterPosition(0);
            RecyclerView.ViewHolder secondDefaultHolder =
                    recyclerView.findViewHolderForAdapterPosition(1);
            assertNotNull(firstDefaultHolder);
            assertNotNull(secondDefaultHolder);
            TextView firstDefaultTitle = firstDefaultHolder.itemView.findViewById(
                    R.id.tv_segmented_title
            );
            TextView secondDefaultTitle = secondDefaultHolder.itemView.findViewById(
                    R.id.tv_segmented_title
            );
            assertEquals("运动服务", firstDefaultTitle.getText().toString());
            assertEquals("寝室监测", secondDefaultTitle.getText().toString());
            MaterialCardView firstDefaultCard = firstDefaultHolder.itemView.findViewById(
                    R.id.card_segmented_list_item
            );
            assertEquals(true, firstDefaultCard.isClickable());

            ListFragment fragment = findListFragment(activity);
            assertNotNull(fragment);
            fragment.submitItems(Arrays.asList(
                    new SegmentedListAdapter.Item(1, "第一项", null, 0, 0),
                    new SegmentedListAdapter.Item(2, "第二项", "辅助说明", 0, 0),
                    new SegmentedListAdapter.Item(
                            3,
                            "第三项",
                            null,
                            R.drawable.list_24px,
                            0
                    )
            ));
        });
        androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation()
                .waitForIdleSync();

        scenario.onActivity(activity -> {
            RecyclerView recyclerView = activity.findViewById(R.id.rv_list);
            assertEquals(3, recyclerView.getAdapter().getItemCount());
            assertEquals(View.VISIBLE, recyclerView.getVisibility());
            assertEquals(
                    View.GONE,
                    activity.findViewById(R.id.tv_list_empty).getVisibility()
            );

            RecyclerView.ViewHolder firstHolder =
                    recyclerView.findViewHolderForAdapterPosition(0);
            RecyclerView.ViewHolder middleHolder =
                    recyclerView.findViewHolderForAdapterPosition(1);
            RecyclerView.ViewHolder lastHolder =
                    recyclerView.findViewHolderForAdapterPosition(2);
            assertNotNull(firstHolder);
            assertNotNull(middleHolder);
            assertNotNull(lastHolder);

            MaterialCardView firstCard =
                    firstHolder.itemView.findViewById(R.id.card_segmented_list_item);
            MaterialCardView middleCard =
                    middleHolder.itemView.findViewById(R.id.card_segmented_list_item);
            MaterialCardView lastCard =
                    lastHolder.itemView.findViewById(R.id.card_segmented_list_item);

            float outerCorner = activity.getResources()
                    .getDimension(R.dimen.segmented_list_outer_corner);
            float innerCorner = activity.getResources()
                    .getDimension(R.dimen.segmented_list_inner_corner);
            assertCornerSize(firstCard, true, outerCorner);
            assertCornerSize(firstCard, false, innerCorner);
            assertCornerSize(middleCard, true, innerCorner);
            assertCornerSize(middleCard, false, innerCorner);
            assertCornerSize(lastCard, true, innerCorner);
            assertCornerSize(lastCard, false, outerCorner);

            TextView middleSupporting = middleHolder.itemView.findViewById(
                    R.id.tv_segmented_supporting
            );
            assertEquals(View.VISIBLE, middleSupporting.getVisibility());
            assertEquals("辅助说明", middleSupporting.getText().toString());

            ImageView lastLeadingIcon = lastHolder.itemView.findViewById(
                    R.id.iv_segmented_leading
            );
            assertEquals(View.VISIBLE, lastLeadingIcon.getVisibility());

            int expectedGap = activity.getResources()
                    .getDimensionPixelSize(R.dimen.segmented_list_item_gap);
            ViewGroup.MarginLayoutParams firstParams =
                    (ViewGroup.MarginLayoutParams) firstCard.getLayoutParams();
            assertEquals(expectedGap, firstParams.bottomMargin);
        });
    }

    @Test
    public void accountSegmentedListShowsSettingEntries() {
        ActivityScenario<MainActivity> scenario = activityRule.getScenario();

        scenario.onActivity(activity -> {
            ViewPager2 pager = activity.findViewById(R.id.view);
            pager.setCurrentItem(2, false);
        });
        androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation()
                .waitForIdleSync();

        scenario.onActivity(activity -> {
            AccountFragment fragment = findAccountFragment(activity);
            assertNotNull(fragment);
            assertNotNull(fragment.getView());

            RecyclerView recyclerView = fragment.getView().findViewById(R.id.rv_list);
            assertEquals(View.VISIBLE, recyclerView.getVisibility());
            assertEquals(3, recyclerView.getAdapter().getItemCount());

            RecyclerView.ViewHolder firstHolder =
                    recyclerView.findViewHolderForAdapterPosition(0);
            RecyclerView.ViewHolder secondHolder =
                    recyclerView.findViewHolderForAdapterPosition(1);
            RecyclerView.ViewHolder thirdHolder =
                    recyclerView.findViewHolderForAdapterPosition(2);
            assertNotNull(firstHolder);
            assertNotNull(secondHolder);
            assertNotNull(thirdHolder);

            assertEquals(
                    "账户名字更改",
                    ((TextView) firstHolder.itemView.findViewById(R.id.tv_segmented_title))
                            .getText().toString()
            );
            assertEquals(
                    "账户学号更改",
                    ((TextView) secondHolder.itemView.findViewById(R.id.tv_segmented_title))
                            .getText().toString()
            );
            assertEquals(
                    "退出账户",
                    ((TextView) thirdHolder.itemView.findViewById(R.id.tv_segmented_title))
                            .getText().toString()
            );
        });
    }

    private static ListFragment findListFragment(MainActivity activity) {
        for (Fragment fragment : activity.getSupportFragmentManager().getFragments()) {
            if (fragment instanceof ListFragment) {
                return (ListFragment) fragment;
            }
        }
        return null;
    }

    private static AccountFragment findAccountFragment(MainActivity activity) {
        for (Fragment fragment : activity.getSupportFragmentManager().getFragments()) {
            if (fragment instanceof AccountFragment) {
                return (AccountFragment) fragment;
            }
        }
        return null;
    }

    private static void assertCornerSize(
            MaterialCardView card,
            boolean top,
            float expected
    ) {
        CornerSize cornerSize = top
                ? card.getShapeAppearanceModel().getTopLeftCornerSize()
                : card.getShapeAppearanceModel().getBottomLeftCornerSize();
        assertEquals(expected, cornerSize.getCornerSize(new RectF()), 0.01f);
    }
}
