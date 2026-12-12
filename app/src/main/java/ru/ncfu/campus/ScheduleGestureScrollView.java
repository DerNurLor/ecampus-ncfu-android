package ru.ncfu.campus;

import android.content.Context;
import android.os.Build;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.ScrollView;

import java.util.function.IntConsumer;
import ru.ncfu.campus.core.HorizontalSwipe;

/** Recognizes sideways paging only in the scrollable schedule, not in the window or header. */
final class ScheduleGestureScrollView extends ScrollView {
    private final HorizontalSwipe swipe;
    private final IntConsumer page;
    private final int edgePadding;
    private final AccessibilityManager accessibility;
    private boolean captured;

    ScheduleGestureScrollView(Context context, IntConsumer page) {
        super(context);
        this.page = page;
        float density = getResources().getDisplayMetrics().density;
        int slop = ViewConfiguration.get(context).getScaledTouchSlop();
        swipe = new HorizontalSwipe(Math.max(2 * slop, 16 * density), 56 * density);
        edgePadding = Math.round(24 * density);
        accessibility = context.getSystemService(AccessibilityManager.class);
    }

    private boolean insidePagingArea(float x) {
        int left = edgePadding, right = edgePadding;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WindowInsets insets = getRootWindowInsets();
            if (insets != null) {
                android.graphics.Insets edges = insets.getSystemGestureInsets();
                left = Math.max(left, edges.left);
                right = Math.max(right, edges.right);
            }
        }
        return x > left && x < getWidth() - right;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                captured = false;
                swipe.begin(event.getX(), event.getY(), insidePagingArea(event.getX())
                        && (accessibility == null || !accessibility.isTouchExplorationEnabled()));
                // Still track drags over empty space, where the base ScrollView can decline DOWN.
                super.dispatchTouchEvent(event);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!captured && swipe.move(event.getX(), event.getY())) {
                    // Cancel the pressed lesson/link and any ScrollView handling exactly once.
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    try {
                        super.dispatchTouchEvent(cancel);
                    } finally {
                        cancel.recycle();
                    }
                    captured = true;
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                swipe.cancel();
                break;
            case MotionEvent.ACTION_UP:
                if (captured) {
                    int direction = swipe.finish(event.getX(), event.getY());
                    captured = false;
                    if (direction != 0) page.accept(direction);
                    return true;
                }
                swipe.cancel();
                break;
            default:
                break;
        }
        if (captured) {
            if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) captured = false;
            return true;
        }
        return super.dispatchTouchEvent(event);
    }
}
