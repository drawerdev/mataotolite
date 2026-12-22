package io.github.drawerdev.musicplayer.lite.ui.widget;

/**
 * Sizes and positions of the desk clock. Pure Java (no Android types). All values are px,
 * measured from the top left corner inside the side and bottom insets.
 */
public final class DeskGeometry {

    public static final class In {
        public float w, h;
        public float density, scaledDensity;
        public float statusBar, margin;
        public boolean compact, ampm;
        /** Widths and heights per 1px of text size. */
        public float clockEm, digitEm, ampmEm, lineEm, titleEm;
    }

    public static final class Out {
        public boolean landscape;
        public float d, cx, cy, r, halfAngle; // halfAngle in degrees
        public float textScale; // sp to px, after shrinking
        public float dateTop, dateBottom, dateRight, datePx;
        public float textWidth, limit;
        public float clockPx, ampmPx, clockTop, clockBottom;
        public float titlePx, titleTop, titleBottom;
        public int titleLines;
        public float artistPx, artistTop, artistBottom;
        public boolean overlap;
    }

    private static final float[] TITLE_SP = {30f, 26f, 22f, 18f};

    private DeskGeometry() {
    }

    public static void solve(In in, Out o) {
        float dp = in.density;
        float m = in.margin;
        o.landscape = in.w > in.h;
        o.d = 1.3f * (o.landscape ? in.h : in.w);
        o.r = o.d * 0.5f + 10f * dp;
        if (o.landscape) {
            // At least 48dp from the edge, so that the play button sits on the disc centre.
            o.cx = in.w - Math.max(0.06f * o.d, 48f * dp);
            o.cy = in.h * 0.5f;
        } else {
            float v = Math.min(0.63f * o.d, 0.46f * in.h);
            o.cx = in.w * 0.5f;
            o.cy = in.h - v + o.d * 0.5f;
        }
        float chord = (o.landscape ? in.h : in.w) * 0.5f + 4f * dp;
        o.halfAngle = (float) Math.toDegrees(Math.asin(Math.min(1.0, chord / o.r)));
        o.textWidth = o.landscape ? o.cx - o.r - 12f * dp - m : in.w - 2f * m;
        o.limit = o.landscape ? in.h - 16f * dp : o.cy - o.r - 10f * dp;

        float full = clockPx(in, o.textWidth);
        // Only very large font settings need more than the first pass.
        for (int pass = 0; pass <= 5; pass++) {
            o.textScale = in.scaledDensity * (1f - 0.1f * pass);
            if (fit(in, o, full) || pass == 5) break;
        }

        o.ampmPx = Math.max(12f * dp, 0.16f * o.clockPx);
        o.dateRight = in.w - m;
        if (o.landscape) {
            float dy = o.cy - o.dateBottom;
            if (Math.abs(dy) < o.r) {
                o.dateRight = Math.min(o.dateRight,
                        o.cx - (float) Math.sqrt(o.r * o.r - dy * dy) - 10f * dp);
            }
        }
        o.overlap = o.clockTop < o.dateBottom - 0.5f || o.titleTop < o.clockBottom - 0.5f
                || o.artistTop < o.titleBottom - 0.5f || o.artistBottom > o.limit + 0.5f;
    }

    private static float clockPx(In in, float width) {
        if (!in.ampm) return width / in.clockEm;
        float gap = 6f * in.density;
        float px = (width - gap) / (in.clockEm + 0.16f * in.ampmEm);
        float minAmpm = 12f * in.density;
        if (0.16f * px < minAmpm) px = (width - gap - minAmpm * in.ampmEm) / in.clockEm;
        return px;
    }

    /** Takes this title size if that many lines fit into the height. */
    private static boolean title(Out o, int size, int lines, float s, float lineEm, float height) {
        if (lines * TITLE_SP[size] * s * lineEm > height) return false;
        o.titlePx = TITLE_SP[size] * s;
        o.titleLines = lines;
        return true;
    }

    /** Places everything at the current text scale; false if the clock had to get too small. */
    private static boolean fit(In in, Out o, float full) {
        float dp = in.density;
        float s = o.textScale;
        o.datePx = 14f * s;
        o.dateTop = in.statusBar + (in.compact ? 8f : 14f) * dp;
        o.dateBottom = o.dateTop + o.datePx * in.lineEm;

        float g1 = 18f * dp;
        float g2 = 24f * dp;
        float ag = 2f * dp;
        float ch = full * in.digitEm;
        float artistSp = 16f;
        float room = o.limit - o.dateBottom - ch - ag - artistSp * s * in.lineEm;
        boolean fits = false;
        // 1. The whole title on one line, 30 to 22sp.
        for (int i = 0; i < 3 && !fits; i++) {
            if (in.titleEm * TITLE_SP[i] * s <= o.textWidth) {
                fits = title(o, i, 1, s, in.lineEm, room - g1 - g2);
            }
        }
        // 2. Two lines, 26 to 18sp, each with the normal gaps and then with tight ones. First the
        // sizes that show the whole title, then the largest one the height allows.
        for (int round = 0; round < 2 && !fits && in.titleEm * TITLE_SP[2] * s > o.textWidth; round++) {
            for (int i = 1; i < TITLE_SP.length && !fits; i++) {
                float px = TITLE_SP[i] * s;
                if (round == 0 && in.titleEm * px > 2f * o.textWidth - px) continue;
                fits = title(o, i, 2, s, in.lineEm, room - g1 - g2);
                if (!fits && title(o, i, 2, s, in.lineEm, room - 22f * dp)) {
                    g1 = 10f * dp;
                    g2 = 12f * dp;
                    fits = true;
                }
            }
        }
        boolean ok = true;
        o.clockPx = full;
        if (!fits) {
            artistSp = 14f;
            o.titlePx = 22f * s;
            o.titleLines = 1;
            float textH = (o.titlePx + artistSp * s) * in.lineEm + ag;
            float free = o.limit - o.dateBottom - g1 - g2 - textH;
            if (free < ch) { // tighten the gaps before shrinking the clock
                g1 = 10f * dp;
                g2 = 12f * dp;
                free = o.limit - o.dateBottom - g1 - g2 - textH;
            }
            ok = free >= Math.min(ch, 32f * dp * in.digitEm);
            ch = Math.max(1f, Math.min(ch, free));
            o.clockPx = ch / in.digitEm;
        }
        o.artistPx = artistSp * s;

        float titleH = o.titleLines * o.titlePx * in.lineEm;
        float artistH = o.artistPx * in.lineEm;
        float extra = Math.max(0f, o.limit - o.dateBottom - g1 - ch - g2 - titleH - ag - artistH);
        if (o.landscape) {
            // Keep the clock and title group near the vertical middle.
            float group = ch + g2 + titleH + ag + artistH;
            o.clockTop = Math.max(o.dateBottom + g1,
                    Math.min((in.h - group) * 0.5f, o.limit - group));
        } else {
            o.clockTop = o.dateBottom + g1 + extra * g1 / (g1 + g2);
            g2 += extra * g2 / (g1 + g2);
        }
        o.clockBottom = o.clockTop + ch;
        o.titleTop = o.clockBottom + g2;
        o.titleBottom = o.titleTop + titleH;
        o.artistTop = o.titleBottom + ag;
        o.artistBottom = o.artistTop + artistH;
        return ok;
    }
}
