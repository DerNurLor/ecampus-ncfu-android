package ru.ncfu.campus.core;

/** Locks a single horizontal drag without competing with vertical scrolling. */
public final class HorizontalSwipe {
    private static final float DOMINANCE = 1.4f;
    private static final int PENDING = 0, HORIZONTAL = 1, REJECTED = 2;

    private final float slop, distance;
    private int state = REJECTED;
    private float startX, startY;

    public HorizontalSwipe(float slop, float distance) {
        this.slop = slop;
        this.distance = Math.max(slop, distance);
    }

    public void begin(float x, float y, boolean allowed) {
        startX = x;
        startY = y;
        state = allowed ? PENDING : REJECTED;
    }

    public boolean move(float x, float y) {
        if (state == PENDING) {
            float dx = Math.abs(x - startX), dy = Math.abs(y - startY);
            if (dx >= slop && dx >= DOMINANCE * dy) state = HORIZONTAL;
            else if (dy >= slop) state = REJECTED;
        }
        return state == HORIZONTAL;
    }

    /** Left advances the schedule; right goes back. */
    public int finish(float x, float y) {
        float dx = x - startX, dy = Math.abs(y - startY);
        boolean commit = state == HORIZONTAL && Math.abs(dx) >= distance && Math.abs(dx) >= DOMINANCE * dy;
        cancel();
        return commit ? (dx < 0 ? 1 : -1) : 0;
    }

    public void cancel() {
        state = REJECTED;
    }
}
