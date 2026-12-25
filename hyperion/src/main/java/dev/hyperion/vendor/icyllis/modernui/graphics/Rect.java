package dev.hyperion.vendor.icyllis.modernui.graphics;

/** Integer bounds adapter for core text. No dependency on an Arc3D GPU context. */
public final class Rect {
    private int x, y, width, height;
    public void union(int l, int t, int r, int b) {
        if (r <= l || b <= t) return;
        if (width > 0 && height > 0) {
            r = Math.max(x + width, r);
            b = Math.max(y + height, b);
            l = Math.min(x, l);
            t = Math.min(y, t);
        }
        x = l; y = t; width = r - l; height = b - t;
    }
    public int x() { return x; }
    public int y() { return y; }
    public int width() { return width; }
    public int height() { return height; }
}
