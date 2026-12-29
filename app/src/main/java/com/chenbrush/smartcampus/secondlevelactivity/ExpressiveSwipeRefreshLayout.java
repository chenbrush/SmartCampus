package com.chenbrush.smartcampus.secondlevelactivity;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.graphics.shapes.CornerRounding;
import androidx.graphics.shapes.Morph;
import androidx.graphics.shapes.RoundedPolygon;
import androidx.graphics.shapes.RoundedPolygonKt;
import androidx.graphics.shapes.ShapesKt;
import androidx.graphics.shapes.Shapes_androidKt;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.loadingindicator.LoadingIndicator;

import java.util.ArrayList;
import java.util.List;

/**
 * 使用 Material 3 Expressive 变形加载图形替代 SwipeRefreshLayout 默认圆环的下拉刷新布局。
 *
 * <p>手势、嵌套滚动、阻尼轨迹与阈值判断仍由 {@link SwipeRefreshLayout} 负责。本类隐藏默认圆环
 * 的绘制内容，但保留其布局位置作为不可见的位置基准，并逐帧让指示图形跟随该位置移动。
 * 下拉阶段只随实际位移完成一次正圆 → 柔瓣图形的展开，不叠加旋转或与手势无关的循环动画；
 * 显形、形变和缩放分开控制：图形先以正圆从顶部边界干净地露出，接近触发线时才逐渐绽放成
 * 柔瓣，避免还在被裁切时就出现突兀的凸起。达到触发线时恰好完成全部变形并恢复常规尺寸，
 * 继续下拉才作克制的放大来反馈拉力。松手后先保留这一帧柔瓣图形，让它沿
 * {@link SwipeRefreshLayout} 自身的回弹轨迹回到落点，并把额外放大平滑收回；到达落点后
 * 才交接给 {@link LoadingIndicator} 的持续形变加载动画。两个阶段使用同一形状、尺寸与中心，
 * 因此既不会在手势结束的瞬间被“捏”一下，也不会一边回弹一边提前播放另一套形变。
 * 未达阈值或刷新结束时，图形随内部圆环一起回弹、缩放并淡出。
 * Material 1.14.0 尚无 Expressive 专用 LoadingIndicator 样式，因此沿用 Material 3 基线样式。</p>
 */
public final class ExpressiveSwipeRefreshLayout extends SwipeRefreshLayout {

    private static final float INDICATOR_MIN_SCALE = 0.72f;
    /** 让图形平稳建立不透明度：起始不过分突兀，也不必长时间停留在淡淡的虚影阶段。 */
    private static final float ALPHA_RAMP_SPEED = 1.5f;
    /**
     * 拖动进度达到该比例后才开始形变。圆环需要先移动约半个阈值才能完全露出顶部边界，
     * 在此前保持正圆，露出阶段才是干净的弧面，不会在边界处出现被截断的毛刺。
     */
    private static final float MORPH_START_PROGRESS = 0.18f;
    /**
     * 越过触发线后继续下拉时，柔瓣图形最多额外放大的比例，用来反馈剩余的拉力。
     * 幅度保持克制，回弹时收回的只是很轻的弹性感。
     */
    private static final float OVERPULL_SCALE_GAIN = 0.04f;

    private final DragMorphView dragMorphView;
    private final LoadingIndicator loadingIndicator;
    private final ViewTreeObserver.OnPreDrawListener indicatorPositionListener =
            new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    if (!syncIndicatorToRefreshCircle()) {
                        stopTrackingIndicator();
                    }
                    return true;
                }
            };

    @Nullable
    private ImageView refreshCircleView;
    @Nullable
    private ViewTreeObserver trackedObserver;
    private boolean trackingIndicator;
    private boolean refreshAnimationActive;
    /** setProgressViewOffset() 使用自定义起点后，圆环静止位置直接等于 end，不再减去起点。 */
    private boolean usingCustomStartOffset;

    public ExpressiveSwipeRefreshLayout(@NonNull Context context) {
        this(context, null);
    }

    public ExpressiveSwipeRefreshLayout(
            @NonNull Context context,
            @Nullable AttributeSet attrs
    ) {
        this(context, attrs, 0);
    }

    public ExpressiveSwipeRefreshLayout(
            @NonNull Context context,
            @Nullable AttributeSet attrs,
            int defStyleAttr
    ) {
        super(context, attrs);
        loadingIndicator = new LoadingIndicator(context);
        loadingIndicator.setVisibility(View.GONE);
        loadingIndicator.setAlpha(0f);
        loadingIndicator.setClickable(false);
        dragMorphView = new DragMorphView(
                context,
                loadingIndicator.getIndicatorSize(),
                resolveIndicatorColor()
        );
        dragMorphView.setVisibility(View.GONE);
        dragMorphView.setAlpha(0f);
        dragMorphView.setClickable(false);
        dragMorphView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();

        // 默认圆环仍由 SwipeRefreshLayout 驱动，但不再参与绘制。
        setColorSchemeColors(Color.TRANSPARENT);
        setProgressBackgroundColorSchemeColor(Color.TRANSPARENT);
        refreshCircleView = findRefreshCircleView();
        if (refreshCircleView != null) {
            refreshCircleView.setElevation(0f);
            refreshCircleView.setImageAlpha(0);
            // 仅透明前景仍会留下背景层的叠加痕迹，整体隐藏才能保证只绘制 Expressive 图形。
            refreshCircleView.setAlpha(0f);
        }

        addView(loadingIndicator, new LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
        ));
        addView(dragMorphView, new LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
        ));
    }

    @Override
    public void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (loadingIndicator.getParent() == this) {
            measureChild(loadingIndicator, widthMeasureSpec, heightMeasureSpec);
            dragMorphView.measure(
                    MeasureSpec.makeMeasureSpec(
                            loadingIndicator.getMeasuredWidth(),
                            MeasureSpec.EXACTLY
                    ),
                    MeasureSpec.makeMeasureSpec(
                            loadingIndicator.getMeasuredHeight(),
                            MeasureSpec.EXACTLY
                    )
            );
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (syncIndicatorToRefreshCircle()) {
            ensureTrackingIndicator();
        } else {
            stopTrackingIndicator();
        }
    }

    @Override
    public void setRefreshing(boolean refreshing) {
        super.setRefreshing(refreshing);
        if (syncIndicatorToRefreshCircle()) {
            ensureTrackingIndicator();
        } else {
            stopTrackingIndicator();
        }
    }

    @Override
    public void setProgressViewOffset(boolean scale, int start, int end) {
        super.setProgressViewOffset(scale, start, end);
        usingCustomStartOffset = true;
        syncAfterOffsetChange();
    }

    @Override
    public void setProgressViewEndTarget(boolean scale, int end) {
        super.setProgressViewEndTarget(scale, end);
        syncAfterOffsetChange();
    }

    @Override
    public void onNestedScroll(
            @NonNull View target,
            int dxConsumed,
            int dyConsumed,
            int dxUnconsumed,
            int dyUnconsumed,
            int type,
            @NonNull int[] consumed
    ) {
        super.onNestedScroll(
                target,
                dxConsumed,
                dyConsumed,
                dxUnconsumed,
                dyUnconsumed,
                type,
                consumed
        );
        if (type != ViewCompat.TYPE_TOUCH) {
            return;
        }
        if (isRefreshCircleActive()) {
            ensureTrackingIndicator();
        }
    }

    @Override
    public void onNestedPreScroll(
            @NonNull View target,
            int dx,
            int dy,
            @NonNull int[] consumed,
            int type
    ) {
        super.onNestedPreScroll(target, dx, dy, consumed, type);
        if (type != ViewCompat.TYPE_TOUCH) {
            return;
        }
        if (isRefreshCircleActive()) {
            ensureTrackingIndicator();
        }
    }

    @Override
    public void onStopNestedScroll(@NonNull View target, int type) {
        super.onStopNestedScroll(target, type);
        if (type != ViewCompat.TYPE_TOUCH) {
            return;
        }
        if (isRefreshCircleActive()) {
            ensureTrackingIndicator();
        } else {
            stopTrackingIndicator();
            hideIndicatorImmediately();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopTrackingIndicator();
        hideIndicatorImmediately();
        super.onDetachedFromWindow();
    }

    @Nullable
    private ImageView findRefreshCircleView() {
        ImageView fallback = null;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!(child instanceof ImageView)
                    || child == loadingIndicator
                    || child == dragMorphView) {
                continue;
            }
            if ("CircleImageView".equals(child.getClass().getSimpleName())) {
                return (ImageView) child;
            }
            if (fallback == null) {
                fallback = (ImageView) child;
            }
        }
        return fallback;
    }

    private void ensureTrackingIndicator() {
        if (trackingIndicator || refreshCircleView == null) {
            return;
        }
        ViewTreeObserver observer = getViewTreeObserver();
        if (!observer.isAlive()) {
            return;
        }
        observer.addOnPreDrawListener(indicatorPositionListener);
        trackedObserver = observer;
        trackingIndicator = true;
    }

    private void stopTrackingIndicator() {
        if (!trackingIndicator) {
            return;
        }
        if (trackedObserver != null && trackedObserver.isAlive()) {
            trackedObserver.removeOnPreDrawListener(indicatorPositionListener);
        }
        trackedObserver = null;
        trackingIndicator = false;
    }

    private boolean isRefreshCircleActive() {
        if (refreshCircleView == null) {
            return false;
        }
        return isRefreshing()
                || refreshCircleView.getVisibility() == View.VISIBLE
                && refreshCircleView.getTop() > getProgressViewStartOffset();
    }

    private void syncAfterOffsetChange() {
        if (refreshCircleView == null) {
            return;
        }
        if (syncIndicatorToRefreshCircle()) {
            ensureTrackingIndicator();
        } else {
            stopTrackingIndicator();
        }
    }

    /**
     * 返回圆环到达刷新阈值时的真实 top。
     *
     * <p>默认路径下，{@link SwipeRefreshLayout} 把 {@code mOriginalOffsetTop}（负的圆环直径）
     * 计入终点，因此圆环实际停在 {@code getProgressViewEndOffset() + getProgressViewStartOffset()}；
     * 直接拿 end offset 会漏掉这段直径，使变形到触发线时仍停留在中途。使用自定义起点时，
     * 圆环则直接停在 end offset。</p>
     */
    private int getPullCompleteOffset() {
        int endOffset = getProgressViewEndOffset();
        return usingCustomStartOffset
                ? endOffset
                : endOffset + getProgressViewStartOffset();
    }

    /**
     * 让 Expressive 指示器对齐 SwipeRefreshLayout 内部圆环的实时位置与进度。
     *
     * @return 圆环仍可见并需要继续逐帧同步时返回 true
     */
    private boolean syncIndicatorToRefreshCircle() {
        if (refreshCircleView == null) {
            hideIndicatorImmediately();
            return false;
        }

        int circleTop = refreshCircleView.getTop();
        int startOffset = getProgressViewStartOffset();
        if (refreshCircleView.getVisibility() != View.VISIBLE || circleTop <= startOffset) {
            hideIndicatorImmediately();
            refreshAnimationActive = false;
            return false;
        }

        positionIndicatorAtCircle(loadingIndicator, circleTop);
        positionIndicatorAtCircle(dragMorphView, circleTop);

        // SwipeRefreshLayout 自身已经完成阻尼，所以这里按圆环真实位移线性映射到 0..1：
        // 正圆到柔瓣的每一段变化都直接跟手，不会前段抢跑、后段只剩平移。
        int pullCompleteOffset = getPullCompleteOffset();
        float pullRange = Math.max(1f, pullCompleteOffset - startOffset);
        float progress = Math.max(0f, Math.min(1f, (circleTop - startOffset) / pullRange));
        // 超过触发线后内部圆环仍会因 slingshot 继续下移，这段时间用来做轻微的回弹放大。
        float overscroll = Math.max(
                0f,
                Math.min(1f, (circleTop - pullCompleteOffset) / pullRange)
        );
        float overscrollEased = 1f - (1f - overscroll) * (1f - overscroll);
        float overpullScale = 1f + OVERPULL_SCALE_GAIN * overscrollEased;
        float circleScale = Math.max(
                0f,
                Math.min(1f, Math.min(refreshCircleView.getScaleX(), refreshCircleView.getScaleY()))
        );

        // 手势触发刷新后，SwipeRefreshLayout 会先花约 200ms 把内部圆环从越线位置减速移回落点。
        // 这段时间仍由拖动态柔瓣接管：它跟随同一个圆环平滑归位，并随 overscroll 减小自然收回
        // 额外放大。只有真正到达落点（或程序化 setRefreshing(true) 已就位）才启动官方循环动画，
        // 避免一次“上跳 + 缩一下 + 立刻换形”同时发生。
        if (isRefreshing() && circleTop <= pullCompleteOffset) {
            refreshAnimationActive = true;
        }

        if (refreshAnimationActive) {
            hideDragMorphView();
            loadingIndicator.setAlpha(circleScale);
            // 正常下拉交接时圆环已在落点，overpullScale 恰好为 1，与拖动态终点严格一致。
            float refreshScale = circleScale * overpullScale;
            loadingIndicator.setScaleX(refreshScale);
            loadingIndicator.setScaleY(refreshScale);
            if (loadingIndicator.getVisibility() != View.VISIBLE) {
                loadingIndicator.setVisibility(View.VISIBLE);
            }
        } else {
            hideLoadingIndicator();
            float scale = (INDICATOR_MIN_SCALE
                    + (1f - INDICATOR_MIN_SCALE) * progress)
                    * circleScale
                    * overpullScale;
            dragMorphView.setMorphProgress(resolveMorphProgress(progress));
            dragMorphView.setAlpha(
                    Math.min(1f, progress * ALPHA_RAMP_SPEED) * circleScale
            );
            dragMorphView.setScaleX(scale);
            dragMorphView.setScaleY(scale);
            if (dragMorphView.getVisibility() != View.VISIBLE) {
                dragMorphView.setVisibility(View.VISIBLE);
            }
        }
        return true;
    }

    /**
     * 将线性拖动进度映射为图形形变进度。
     *
     * <p>圆 → 柔瓣的多边形插值在视觉上前段更明显：若直接线性映射，图形刚露出边界就已有
     * 大半柔瓣轮廓，后面一长段只剩平移，看起来像前段突然“涨开”、后段停住。这里先保持
     * 一小段纯正圆，再以两端导数为零的平滑曲线完成剩余形变：露出阶段干净，绽放阶段连贯，
     * 到达触发线时仍严格收束到 1，与官方加载动画的首帧对齐。</p>
     */
    private static float resolveMorphProgress(float progress) {
        float normalized = Math.max(
                0f,
                Math.min(1f, (progress - MORPH_START_PROGRESS) / (1f - MORPH_START_PROGRESS))
        );
        return normalized * normalized * (3f - 2f * normalized);
    }

    private void positionIndicatorAtCircle(View indicator, int circleTop) {
        int indicatorWidth = indicator.getMeasuredWidth();
        int indicatorHeight = indicator.getMeasuredHeight();
        int circleCenterX = refreshCircleView.getLeft() + refreshCircleView.getWidth() / 2;
        int circleCenterY = circleTop + refreshCircleView.getHeight() / 2;
        int indicatorLeft = circleCenterX - indicatorWidth / 2;
        int indicatorTop = circleCenterY - indicatorHeight / 2;
        int indicatorRight = indicatorLeft + indicatorWidth;
        int indicatorBottom = indicatorTop + indicatorHeight;

        if (indicator.getLeft() != indicatorLeft
                || indicator.getTop() != indicatorTop
                || indicator.getRight() != indicatorRight
                || indicator.getBottom() != indicatorBottom) {
            indicator.layout(
                    indicatorLeft,
                    indicatorTop,
                    indicatorRight,
                    indicatorBottom
            );
        }
    }

    private int resolveIndicatorColor() {
        int[] colors = loadingIndicator.getIndicatorColor();
        return colors != null && colors.length > 0 ? colors[0] : Color.WHITE;
    }

    private void hideIndicatorImmediately() {
        refreshAnimationActive = false;
        hideLoadingIndicator();
        hideDragMorphView();
    }

    private void hideLoadingIndicator() {
        if (loadingIndicator.getVisibility() != View.GONE) {
            loadingIndicator.setVisibility(View.GONE);
        }
        loadingIndicator.setAlpha(0f);
    }

    private void hideDragMorphView() {
        if (dragMorphView.getVisibility() != View.GONE) {
            dragMorphView.setVisibility(View.GONE);
        }
        dragMorphView.setAlpha(0f);
    }

    /**
     * 拖动阶段的静态 Expressive 图形。
     *
     * <p>使用与 Material {@link LoadingIndicator} 相同的归一化形状、填充方式、画布方向与尺寸，
     * 但只按手势进度绘制一帧形态，不启动任何循环动画。进度为 1 时绘制结果与
     * {@link LoadingIndicator} 启动时的首帧一致，便于松手后无缝交接。形状通过公开的
     * graphics-shapes API 构建，不直接访问受限的 MaterialShapes 字段。</p>
     */
    private static final class DragMorphView extends View {

        /**
         * 与官方 LoadingIndicator 首帧一致的画布方向。整个拖动过程保持固定，避免椭圆在展开时
         * 一边变形一边扭转；终点仍与加载动画对齐，因此松手交接不会跳变。
         */
        private static final float CANVAS_ROTATION_DEGREES = -90f;
        private static final Morph DRAG_MORPH = createDragMorph();

        private final int indicatorSize;
        private final Paint indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path indicatorPath = new Path();
        private final Matrix indicatorPathTransform = new Matrix();
        private float morphProgress;

        DragMorphView(@NonNull Context context, int indicatorSize, int indicatorColor) {
            super(context);
            this.indicatorSize = indicatorSize;
            indicatorPaint.setColor(indicatorColor);
            indicatorPaint.setStyle(Paint.Style.FILL);
        }

        void setMorphProgress(float progress) {
            float clamped = Math.max(0f, Math.min(1f, progress));
            if (morphProgress != clamped) {
                morphProgress = clamped;
                invalidate();
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            super.onDraw(canvas);
            if (morphProgress <= 0f) {
                return;
            }
            int saveCount = canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            canvas.rotate(CANVAS_ROTATION_DEGREES);
            Shapes_androidKt.toPath(DRAG_MORPH, morphProgress, indicatorPath);
            indicatorPathTransform.setScale(indicatorSize / 2f, indicatorSize / 2f);
            indicatorPath.transform(indicatorPathTransform);
            canvas.drawPath(indicatorPath, indicatorPaint);
            canvas.restoreToCount(saveCount);
        }

        private static Morph createDragMorph() {
            RoundedPolygon start = normalizeToUnitSquare(
                    ShapesKt.circle(RoundedPolygon.Companion)
            );
            RoundedPolygon end = normalizeToUnitSquare(createSoftBurst());
            return new Morph(start, end);
        }

        /**
         * 构建 Material Expressive 的柔瓣星形轮廓。
         *
         * <p>基础轮廓由两组交替的圆角顶点绕中心均布形成；结果与官方 LoadingIndicator
         * 起始形状的几何定义一致，从而保证达到阈值松手时与官方动画首帧平滑衔接。</p>
         */
        private static RoundedPolygon createSoftBurst() {
            final float centerX = 0.5f;
            final float centerY = 0.5f;
            final int repetitions = 10;
            final float[] baseX = {0.193f, 0.176f};
            final float[] baseY = {0.277f, 0.055f};
            final CornerRounding rounding = new CornerRounding(0.053f, 0f);
            float angleStep = (float) (2d * Math.PI / repetitions);

            float[] angles = new float[baseX.length];
            float[] radii = new float[baseX.length];
            for (int i = 0; i < baseX.length; i++) {
                float dx = baseX[i] - centerX;
                float dy = baseY[i] - centerY;
                angles[i] = (float) Math.atan2(dy, dx);
                radii[i] = (float) Math.hypot(dx, dy);
            }

            int vertexCount = baseX.length * repetitions;
            float[] vertices = new float[vertexCount * 2];
            List<CornerRounding> roundings = new ArrayList<>(vertexCount);
            int vertexIndex = 0;
            for (int repetition = 0; repetition < repetitions; repetition++) {
                for (int i = 0; i < baseX.length; i++) {
                    float angle = angles[i] + angleStep * repetition;
                    vertices[vertexIndex * 2] =
                            (float) (radii[i] * Math.cos(angle)) + centerX;
                    vertices[vertexIndex * 2 + 1] =
                            (float) (radii[i] * Math.sin(angle)) + centerY;
                    roundings.add(rounding);
                    vertexIndex++;
                }
            }
            return RoundedPolygonKt.RoundedPolygon(
                    vertices,
                    CornerRounding.Unrounded,
                    roundings,
                    centerX,
                    centerY
            );
        }

        /**
         * 将图形按最大边界等比居中到 (-1,-1) → (1,1)，与 LoadingIndicator 的归一化一致。
         */
        private static RoundedPolygon normalizeToUnitSquare(RoundedPolygon polygon) {
            float[] boundsValues = polygon.calculateMaxBounds(new float[4]);
            RectF sourceBounds = new RectF(
                    boundsValues[0],
                    boundsValues[1],
                    boundsValues[2],
                    boundsValues[3]
            );
            float scale = Math.min(
                    2f / sourceBounds.width(),
                    2f / sourceBounds.height()
            );
            Matrix normalization = new Matrix();
            normalization.setScale(scale, scale);
            normalization.preTranslate(-sourceBounds.centerX(), -sourceBounds.centerY());
            return Shapes_androidKt.transformed(polygon, normalization);
        }
    }
}
