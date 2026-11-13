package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.Scroller;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight horizontal Panorama container supporting touch drag, fling, snap points,
 * and continuous parallax scroll offsets without ViewPager or View.setTranslationX (API 7+).
 */
public final class PanoramaPager extends ViewGroup {

    public interface OnPageScrollListener {
        void onPageScroll(int scrollX, int pageStep);
        void onPageSelected(int index);
    }

    private final Scroller scroller;
    private final int touchSlop;
    private final int maxFlingVelocity;
    private final int minFlingVelocity;
    private final float density;

    private final List<View> pages = new ArrayList<View>();
    private VelocityTracker velocityTracker;
    private OnPageScrollListener scrollListener;

    private int currentPage = 0;
    private int pageStep = 1;
    private int pageWidth = 1;
    private int maxScrollX = 0;

    private boolean isDragging = false;
    private float downX;
    private float downY;
    private float lastX;

    public PanoramaPager(Context context) {
        super(context);
        this.scroller = new Scroller(context);
        setClipChildren(true);
        ViewConfiguration vc = ViewConfiguration.get(context);
        this.touchSlop = vc.getScaledTouchSlop();
        this.maxFlingVelocity = vc.getScaledMaximumFlingVelocity();
        this.minFlingVelocity = vc.getScaledMinimumFlingVelocity();
        this.density = context.getResources().getDisplayMetrics().density;
    }

    public void setOnPageScrollListener(OnPageScrollListener listener) {
        this.scrollListener = listener;
    }

    public void setPages(List<View> newPages, int selectIndex) {
        removeAllViews();
        pages.clear();
        if (newPages != null) {
            for (int i = 0; i < newPages.size(); i++) {
                View v = newPages.get(i);
                if (v instanceof ViewGroup) {
                    ((ViewGroup) v).setClipChildren(true);
                }
                pages.add(v);
                addView(v);
            }
        }
        int clamped = Math.max(0, Math.min(pages.size() - 1, selectIndex));
        this.currentPage = clamped;
        requestLayout();
        post(new Runnable() {
            @Override
            public void run() {
                snapToPage(currentPage, false);
            }
        });
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getPageCount() {
        return pages.size();
    }

    public int getPageStep() {
        return pageStep;
    }

    public int getPageSnapX(int index) {
        if (pages.isEmpty()) return 0;
        if (index <= 0) return 0;
        int raw = index * pageStep;
        return Math.min(raw, maxScrollX);
    }

    public void snapToPage(int index, boolean smooth) {
        if (pages.isEmpty()) return;
        int targetPage = Math.max(0, Math.min(pages.size() - 1, index));
        int targetX = getPageSnapX(targetPage);
        currentPage = targetPage;

        if (!scroller.isFinished()) {
            scroller.abortAnimation();
        }
        int startX = getScrollX();
        int dx = targetX - startX;
        if (smooth && Math.abs(dx) > 0) {
            int duration = Math.min(360, Math.max(180, (int) (Math.abs(dx) * 0.45f)));
            scroller.startScroll(startX, 0, dx, 0, duration);
            invalidate();
        } else {
            scrollTo(targetX, 0);
            dispatchScrollProgress();
        }
        if (scrollListener != null) {
            scrollListener.onPageSelected(currentPage);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);

        pageWidth = Math.max(1, width);
        pageStep = pageWidth;
        maxScrollX = Math.max(0, (pages.size() - 1) * pageWidth);

        int childWSpec = MeasureSpec.makeMeasureSpec(pageWidth, MeasureSpec.EXACTLY);
        int childHSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
        for (int i = 0; i < pages.size(); i++) {
            pages.get(i).measure(childWSpec, childHSpec);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int height = b - t;
        int x = 0;
        for (int i = 0; i < pages.size(); i++) {
            View child = pages.get(i);
            int w = child.getMeasuredWidth();
            child.layout(x, 0, x + w, height);
            x += pageWidth;
        }
        int clampedX = Math.max(0, Math.min(maxScrollX, getScrollX()));
        if (changed) {
            clampedX = getPageSnapX(currentPage);
        }
        if (getScrollX() != clampedX) {
            scrollTo(clampedX, 0);
        }
        dispatchScrollProgress();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getAction() & MotionEvent.ACTION_MASK;
        if (action == MotionEvent.ACTION_MOVE && isDragging) {
            return true;
        }
        float x = ev.getX();
        float y = ev.getY();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                lastX = x;
                isDragging = !scroller.isFinished();
                if (isDragging) {
                    scroller.abortAnimation();
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(x - downX);
                float dy = Math.abs(y - downY);
                if (dx > touchSlop && dx > dy * 1.15f) {
                    float deltaX = x - lastX;
                    if (deltaX == 0f) {
                        deltaX = x - downX;
                    }
                    if (canChildScrollHorizontally(this, deltaX, Math.round(x), Math.round(y))) {
                        return false;
                    }
                    isDragging = true;
                    lastX = x;
                    initVelocityTracker();
                    velocityTracker.addMovement(ev);
                    return true;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                isDragging = false;
                recycleVelocityTracker();
                break;
        }
        return isDragging;
    }

    private static boolean canChildScrollHorizontally(ViewGroup parent, float deltaX, int x, int y) {
        int scrolledX = x + parent.getScrollX();
        int scrolledY = y + parent.getScrollY();
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            if (scrolledX >= child.getLeft() && scrolledX < child.getRight()
                    && scrolledY >= child.getTop() && scrolledY < child.getBottom()) {
                int childX = scrolledX - child.getLeft();
                int childY = scrolledY - child.getTop();
                if (child instanceof ViewGroup) {
                    if (canChildScrollHorizontally((ViewGroup) child, deltaX, childX, childY)) {
                        return true;
                    }
                }
                if (child instanceof HorizontalScrollView) {
                    HorizontalScrollView hsv = (HorizontalScrollView) child;
                    if (hsv.getChildCount() > 0) {
                        View inner = hsv.getChildAt(0);
                        int availW = hsv.getWidth() - hsv.getPaddingLeft() - hsv.getPaddingRight();
                        int maxScroll = Math.max(0, inner.getWidth() - availW);
                        int hsvScrollX = hsv.getScrollX();
                        if (deltaX < 0f && hsvScrollX < maxScroll) {
                            return true;
                        }
                        if (deltaX > 0f && hsvScrollX > 0) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (pages.isEmpty()) return false;
        initVelocityTracker();
        velocityTracker.addMovement(ev);

        int action = ev.getAction() & MotionEvent.ACTION_MASK;
        float x = ev.getX();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (!scroller.isFinished()) {
                    scroller.abortAnimation();
                }
                downX = x;
                downY = ev.getY();
                lastX = x;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!isDragging && Math.abs(x - downX) > touchSlop) {
                    isDragging = true;
                }
                if (isDragging) {
                    int delta = Math.round(lastX - x);
                    int next = Math.max(0, Math.min(maxScrollX, getScrollX() + delta));
                    scrollTo(next, 0);
                    dispatchScrollProgress();
                }
                lastX = x;
                return true;
            case MotionEvent.ACTION_UP:
                int targetPage = resolveSnapPage();
                recycleVelocityTracker();
                isDragging = false;
                snapToPage(targetPage, true);
                return true;
            case MotionEvent.ACTION_CANCEL:
                recycleVelocityTracker();
                isDragging = false;
                snapToPage(currentPage, true);
                return true;
        }
        return true;
    }

    private int resolveSnapPage() {
        if (velocityTracker != null) {
            velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity);
            float vx = velocityTracker.getXVelocity();
            int snapThreshold = Math.max(minFlingVelocity * 2, Math.round(280 * density));
            if (vx < -snapThreshold && currentPage + 1 < pages.size()) {
                return currentPage + 1;
            }
            if (vx > snapThreshold && currentPage - 1 >= 0) {
                return currentPage - 1;
            }
        }
        int sx = getScrollX();
        int bestPage = 0;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < pages.size(); i++) {
            int d = Math.abs(sx - getPageSnapX(i));
            if (d < bestDist) {
                bestDist = d;
                bestPage = i;
            }
        }
        return bestPage;
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            dispatchScrollProgress();
            postInvalidate();
        }
    }

    private void dispatchScrollProgress() {
        if (scrollListener != null) {
            scrollListener.onPageScroll(getScrollX(), pageStep);
        }
    }

    private void initVelocityTracker() {
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
        }
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }
}
