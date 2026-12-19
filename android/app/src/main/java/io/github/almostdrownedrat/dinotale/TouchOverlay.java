// TouchOverlay - on-screen N64 buttons drawn over SDL's surface (Canvas only, nothing in the game's render path).
// Modelled on Orta Recompiled for Android's touch controls (almost-drowned-rat, TouchOverlay.java, 2026-11-11):
// a floating stick (it centres where the thumb lands in the left part of the screen), A / B and the four C buttons
// right, Z / L / R at the top, START bottom centre; the D-pad exists but is hidden until shown in the touch menu.
// Mode AUTOMATIC hides the buttons while a real controller is used and a touch brings them back, ALWAYS keeps
// them, OFF never shows them. Layout, size, hidden buttons and opacity are per device (SharedPreferences
// "touch"); TouchControls' menu edits them. Touches outside the buttons fall through to SDL (touch as a mouse).
// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.almostdrownedrat.dinotale;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class TouchOverlay extends View {
    /** Bit numbers of the buttons; the native side maps them (A..D-RIGHT = the N64 buttons). */
    public static final int A = 0, B = 1, Z = 2, L = 3, R = 4, START = 5, CU = 6, CD = 7, CL = 8, CR = 9,
                            DU = 10, DD = 11, DL = 12, DR = 13, STICK = 14, N = 15;
    static final String[] NAMES = { "A", "B", "Z", "L", "R", "START", "C-UP", "C-DOWN", "C-LEFT", "C-RIGHT",
                                    "D-PAD UP", "D-PAD DOWN", "D-PAD LEFT", "D-PAD RIGHT", "STICK" };
    private static final String[] LABELS = { "A", "B", "Z", "L", "R", "START", "▲", "▼", "◀", "▶",
                                             "▲", "▼", "◀", "▶", "" };
    static final int MODE_AUTO = 0, MODE_ALWAYS = 1, MODE_OFF = 2;

    /** Where the state goes: buttons = one bit per control above, the stick in -1..1 (y down = +). */
    public interface Sink { void send(int buttons, float x, float y); }

    static boolean hiddenByDefault(int i) { return i >= DU && i <= DR; }
    private static boolean centred(int i) { return i == START; }               // x 0 = the screen's centre
    private static boolean wide(int i) { return i == Z || i == L || i == R || i == START; }
    /** N64 colours: A blue, B green, C yellow, START red, the rest grey */
    private static int tint(int i) {
        if (i == A) return 0xFF3F6FE0;
        if (i == B) return 0xFF2FA84F;
        if (i >= CU && i <= CR) return 0xFFE8C030;
        if (i == START) return 0xFFD03A3A;
        return 0xFFFFFFFF;
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG),
                        text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final SharedPreferences prefs;
    private final Sink sink;
    // control centres in dp from an anchor corner: x >= 0 from the left, x < 0 from the right; same for y (bottom)
    private final float[] cx = new float[N], cy = new float[N], r = new float[N], sc = new float[N];
    private final boolean[] hidden = new boolean[N];
    private float gscale = 1f, sens = 1f;
    private boolean fixedStick;                       // the stick: fixed at its rest place (GTA 2 issue #1), else floating
    // editor: snap to a grid (GTA 2 issue #12, like PPSSPP's Snap / Grid): the lines run out from the screen's centre,
    // so mirrored buttons left and right land on the same lines; sizes snap to steps of 10 %
    private boolean snap;
    private int grid = 16;                            // dp
    static final int GRID_MIN = 8, GRID_MAX = 64, GRID_STEP = 4;
    // Portrait (Rotation, GTA 2 issue #18): the picture sits at the top edge, the controls in the space below it - a
    // layout of its own (keys with a "p" in front); sizes, opacity, stick and editor settings are shared.
    private boolean portrait;
    private String key(String k) { return portrait ? "p" + k : k; }
    private int mode = MODE_AUTO, opacity = 50;
    private boolean padActive, editing, gameRunning, gameMenuOpen;
    private final int[] owner = new int[N];
    private float stickOx, stickOy, stickX, stickY;
    private int dragControl = -1;
    private float dragDx, dragDy, pinchStart, pinchScale;
    private Runnable onVisibility;

    public TouchOverlay(Context ctx, Sink sink) {
        super(ctx);
        this.sink = sink;
        dp = ctx.getResources().getDisplayMetrics().density;
        prefs = ctx.getSharedPreferences("touch", Context.MODE_PRIVATE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
        line.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < N; i++) owner[i] = -1;
        load();
    }

    private void defaults() {
        if (portrait) { portraitDefaults(); return; }
        float[][] d = {                      // x, y (dp; negative = from the right / bottom), radius
            { -150, -75, 36 },   /* A */      { -225, -135, 32 },  /* B */
            { 75, 48, 34 },      /* Z */      { 200, 48, 30 },     /* L */     { -75, 48, 34 },   /* R */
            { 0, -36, 26 },      /* START (x 0 = centre) */
            { -85, -240, 23 },   /* C-UP */   { -85, -140, 23 },   /* C-DOWN */
            { -135, -190, 23 },  /* C-LEFT */ { -35, -190, 23 },   /* C-RIGHT */
            { 300, -190, 22 },   /* D-UP */   { 300, -90, 22 },    /* D-DOWN */
            { 250, -140, 22 },   /* D-LEFT */ { 350, -140, 22 },   /* D-RIGHT */
            { 150, -150, 70 },   /* STICK: the rest place of the floating stick */
        };
        for (int i = 0; i < N; i++) { cx[i] = d[i][0]; cy[i] = d[i][1]; r[i] = d[i][2]; }
    }

    /** The portrait start layout: everything anchored to the bottom, below a 4:3 picture on a phone (~390 x 870 dp):
     *  the stick and A / B in the lower half, the C buttons above A / B, L / Z left and R right further up, START at
     *  the bottom centre; the (hidden) D-pad above the stick. */
    private void portraitDefaults() {
        float[][] d = {
            { -70, -110, 36 },   /* A */      { -140, -150, 32 },  /* B */
            { 70, -345, 34 },    /* Z */      { 70, -400, 30 },    /* L */     { -70, -400, 34 },  /* R */
            { 0, -36, 26 },      /* START (x 0 = centre) */
            { -85, -300, 23 },   /* C-UP */   { -85, -200, 23 },   /* C-DOWN */
            { -135, -250, 23 },  /* C-LEFT */ { -35, -250, 23 },   /* C-RIGHT */
            { 100, -340, 22 },   /* D-UP */   { 100, -240, 22 },   /* D-DOWN */
            { 50, -290, 22 },    /* D-LEFT */ { 150, -290, 22 },   /* D-RIGHT */
            { 100, -150, 70 },   /* STICK */
        };
        for (int i = 0; i < N; i++) { cx[i] = d[i][0]; cy[i] = d[i][1]; r[i] = d[i][2]; }
    }

    private void load() {
        defaults();
        for (int i = 0; i < N; i++) {
            cx[i] = prefs.getFloat(key("x" + i), cx[i]);
            cy[i] = prefs.getFloat(key("y" + i), cy[i]);
            hidden[i] = prefs.getBoolean(key("h" + i), hiddenByDefault(i));
            sc[i] = prefs.getFloat(key("s" + i), 1f);
        }
        gscale = prefs.getFloat("gscale", 1f);
        sens = prefs.getFloat("sens", 1f);
        fixedStick = prefs.getBoolean("fixedstick", false);
        snap = prefs.getBoolean("snap", false);
        grid = Math.max(GRID_MIN, Math.min(GRID_MAX, prefs.getInt("grid", 16)));
        mode = prefs.getInt("mode", MODE_AUTO);
        opacity = prefs.getInt("opacity", 50);
        updateVisibility();
    }

    void save() {
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < N; i++) {
            e.putFloat(key("x" + i), cx[i]).putFloat(key("y" + i), cy[i]).putBoolean(key("h" + i), hidden[i]).putFloat(key("s" + i), sc[i]);
        }
        e.putFloat("gscale", gscale).putFloat("sens", sens).putInt("mode", mode).putInt("opacity", opacity)
         .putBoolean("fixedstick", fixedStick).putBoolean("snap", snap).putInt("grid", grid).apply();
    }

    void resetLayout() {
        defaults();
        gscale = 1f;
        for (int i = 0; i < N; i++) { hidden[i] = hiddenByDefault(i); sc[i] = 1f; }
        save();
        invalidate();
    }

    int getMode() { return mode; }
    void setMode(int m) { mode = m; if (m != MODE_AUTO) padActive = false; save(); release(); updateVisibility(); }
    int getOpacity() { return opacity; }
    void setOpacity(int o) { opacity = o; save(); invalidate(); }
    float getScale() { return gscale; }
    void setScale(float s) { gscale = s; save(); invalidate(); }
    boolean getFixedStick() { return fixedStick; }
    void setFixedStick(boolean f) { fixedStick = f; save(); invalidate(); }
    boolean getSnap() { return snap; }
    void setSnap(boolean v) { snap = v; save(); invalidate(); }
    int getGrid() { return grid; }
    void setGrid(int g) { grid = Math.max(GRID_MIN, Math.min(GRID_MAX, g)); save(); invalidate(); }
    /** a position in pixels on the grid: whole grid steps away from the screen's centre c */
    private float snapPx(float v, float c) { float g = grid * dp; return c + Math.round((v - c) / g) * g; }
    float getSensitivity() { return sens; }
    void setSensitivity(float s) { sens = s; save(); }
    boolean isHidden(int i) { return hidden[i]; }
    void setHidden(int i, boolean h) { hidden[i] = h; save(); invalidate(); }
    void setEditing(boolean e) { editing = e; release(); updateVisibility(); invalidate(); }
    boolean isEditing() { return editing; }
    void setOnVisibility(Runnable r) { onVisibility = r; }

    /** A real controller was used: AUTOMATIC hides the buttons (and releases everything). */
    void onGamepadInput() {
        if (padActive || mode != MODE_AUTO || editing) return;
        padActive = true;
        release();
        updateVisibility();
    }

    /** A touch while the buttons are hidden by AUTOMATIC: they come back. */
    void onTouchWhileHidden() {
        if (mode == MODE_AUTO && padActive) { padActive = false; updateVisibility(); }
    }

    /** The game itself is running (not its launcher screen): the buttons may show. */
    void setGameRunning(boolean on) {
        if (gameRunning == on) return;
        gameRunning = on;
        if (on) {
            // a controller already connected (the Odin 2 Portal's own controls): AUTOMATIC starts hidden
            for (int id : android.view.InputDevice.getDeviceIds()) {
                android.view.InputDevice dv = android.view.InputDevice.getDevice(id);
                if (dv != null && !dv.isVirtual() && (dv.getSources() & android.view.InputDevice.SOURCE_GAMEPAD)
                        == android.view.InputDevice.SOURCE_GAMEPAD) padActive = true;
            }
        } else {
            release();
        }
        updateVisibility();
    }
    boolean isGameRunning() { return gameRunning; }

    /** The game's own menu is open: the buttons step aside so touches reach the menu. */
    void setGameMenuOpen(boolean on) {
        if (gameMenuOpen == on) return;
        gameMenuOpen = on;
        if (on) release();
        updateVisibility();
    }

    boolean isGameMenuOpen() { return gameMenuOpen; }
    boolean shown() { return getVisibility() == VISIBLE; }

    private void updateVisibility() {
        boolean show = gameRunning && (editing || (!gameMenuOpen && (mode == MODE_ALWAYS || (mode == MODE_AUTO && !padActive))));
        int v = show ? VISIBLE : INVISIBLE;
        if (getVisibility() != v) {
            setVisibility(v);
            android.util.Log.i("TouchControls", "buttons " + (show ? "shown" : "hidden") + " (" + getWidth() + "x" + getHeight() + ")");
        }
        if (onVisibility != null) onVisibility.run();
    }

    private float px(int i) { float w = getWidth(); return centred(i) ? w / 2 + cx[i] * dp : cx[i] >= 0 ? cx[i] * dp : w + cx[i] * dp; }
    private float py(int i) { float h = getHeight(); return cy[i] >= 0 ? cy[i] * dp : h + cy[i] * dp; }
    private float rad(int i) { return r[i] * sc[i] * gscale * dp; }

    /** Whether a finger landing here belongs to the controls (a button, or the floating stick's zone). */
    boolean takesTouch(float x, float y) { return hit(x, y) >= 0; }

    private int hit(float x, float y) {
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < N; i++) {                       // the nearest button whose (slightly larger) area is hit
            if (i == STICK || (hidden[i] && !editing)) continue;
            float dx = x - px(i), dy = y - py(i), rr = rad(i) * (wide(i) ? 1.4f : 1f) + 10 * dp, d = dx * dx + dy * dy;
            if (d <= rr * rr && d < bestD) { best = i; bestD = d; }
        }
        if (best >= 0) return best;
        if (editing || (fixedStick && !hidden[STICK])) {   // fixed: its circle and a margin around it
            float dx = x - px(STICK), dy = y - py(STICK), rr = rad(STICK) * (editing ? 1f : 1.5f);
            return dx * dx + dy * dy <= rr * rr ? STICK : -1;
        }
        // the floating stick's zone: the left 40 % of the screen, its lower 75 % (portrait: left half, below 45 %)
        if (!hidden[STICK] && x < getWidth() * (portrait ? 0.5f : 0.4f) && y > getHeight() * (portrait ? 0.45f : 0.25f)) return STICK;
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), idx = e.getActionIndex(), id = e.getPointerId(idx);
        if (editing) return editTouch(e, a, idx);
        switch (a) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int c = hit(e.getX(idx), e.getY(idx));
                if (c < 0) return a != MotionEvent.ACTION_DOWN;    // not ours: SDL gets the gesture
                owner[c] = id;
                if (c == STICK && fixedStick) {   // fixed: the origin is the rest place, the first touch already deflects
                    stickOx = px(STICK); stickOy = py(STICK);
                    float max = rad(STICK) / sens, dx = (e.getX(idx) - stickOx) / max, dy = (e.getY(idx) - stickOy) / max;
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    if (len > 1) { dx /= len; dy /= len; }
                    stickX = dx; stickY = dy;
                } else if (c == STICK) { stickOx = e.getX(idx); stickOy = e.getY(idx); stickX = 0; stickY = 0; }
                else performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int p = 0; p < e.getPointerCount(); p++) {
                    if (owner[STICK] != e.getPointerId(p)) continue;
                    float max = rad(STICK) / sens;            // higher sensitivity: full deflection sooner
                    float dx = (e.getX(p) - stickOx) / max, dy = (e.getY(p) - stickOy) / max;
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    if (len > 1) { dx /= len; dy /= len; }
                    stickX = dx; stickY = dy;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                for (int i = 0; i < N; i++) {
                    if (owner[i] == id || a == MotionEvent.ACTION_CANCEL) {
                        owner[i] = -1;
                        if (i == STICK) { stickX = 0; stickY = 0; }
                    }
                }
                break;
            default:
                break;
        }
        send();
        invalidate();
        return true;
    }

    private boolean editTouch(MotionEvent e, int a, int idx) {
        float x = e.getX(idx), y = e.getY(idx);
        if (a == MotionEvent.ACTION_DOWN) {
            dragControl = hit(x, y);
            pinchStart = 0;
            if (dragControl >= 0) { dragDx = px(dragControl) - x; dragDy = py(dragControl) - y; }
        } else if (a == MotionEvent.ACTION_POINTER_DOWN && dragControl >= 0 && e.getPointerCount() == 2) {
            pinchStart = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));   // second finger: resize
            pinchScale = sc[dragControl];
        } else if (a == MotionEvent.ACTION_MOVE && dragControl >= 0 && pinchStart > 0 && e.getPointerCount() >= 2) {
            float d = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
            float sz = Math.max(0.5f, Math.min(2.5f, pinchScale * d / pinchStart));
            sc[dragControl] = snap ? Math.round(sz * 10f) / 10f : sz;
            invalidate();
        } else if (a == MotionEvent.ACTION_MOVE && dragControl >= 0 && pinchStart == 0) {
            float nx = e.getX() + dragDx, ny = e.getY() + dragDy, w = getWidth(), h = getHeight();
            if (snap) { nx = snapPx(nx, w / 2); ny = snapPx(ny, h / 2); }
            int c = dragControl;
            if (centred(c)) cx[c] = (nx - w / 2) / dp;
            else cx[c] = nx < w / 2 ? nx / dp : (nx - w) / dp;
            cy[c] = ny < h / 2 ? ny / dp : (ny - h) / dp;
            invalidate();
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            dragControl = -1;
            save();
        }
        return true;
    }

    /** Lets go of everything (menu opening, controller used, game menu up): no button stays held. */
    void release() {
        for (int i = 0; i < N; i++) owner[i] = -1;
        stickX = stickY = 0;
        send();
        invalidate();
    }

    private void send() {
        int b = 0;
        for (int i = 0; i < N; i++) if (owner[i] >= 0 && i != STICK) b |= 1 << i;
        try { sink.send(b, stickX, stickY); } catch (UnsatisfiedLinkError ignored) { /* native library not ready */ }
    }

    /** A new size (rotation): the other orientation's own layout, nothing held across the turn. */
    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w > 0 && h > 0 && (h > w) != portrait) {
            portrait = h > w;
            for (int i = 0; i < N; i++) owner[i] = -1;
            dragControl = -1;
            stickX = stickY = 0;
            send();
            load();
        }
        android.util.Log.i("TouchControls", "controls " + ow + "x" + oh + " -> " + w + "x" + h + (portrait ? " (portrait)" : ""));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int al = editing ? 200 : opacity * 255 / 100;
        if (editing && snap) {   // the grid: thin lines, the centre lines thicker (PPSSPP's SnapGrid)
            float w = getWidth(), h = getHeight(), g = grid * dp;
            line.setColor(Color.argb(60, 255, 255, 255));
            line.setStrokeWidth(Math.max(1f, dp / 2));
            for (float x = w / 2 - (int) (w / 2 / g) * g; x < w; x += g) c.drawLine(x, 0, x, h, line);
            for (float y = h / 2 - (int) (h / 2 / g) * g; y < h; y += g) c.drawLine(0, y, w, y, line);
            line.setColor(Color.argb(110, 255, 255, 255));
            line.setStrokeWidth(2 * dp);
            c.drawLine(w / 2, 0, w / 2, h, line);
            c.drawLine(0, h / 2, w, h / 2, line);
        }
        line.setStrokeWidth(2 * dp);
        for (int i = 0; i < N; i++) {
            if (hidden[i] && !editing) continue;
            float x = px(i), y = py(i), rr = rad(i);
            int al2 = hidden[i] ? al / 3 : al;                // hidden ones show faintly in the editor
            if (i == STICK) {
                float ox = owner[STICK] >= 0 ? stickOx : x, oy = owner[STICK] >= 0 ? stickOy : y;
                fill.setColor(Color.argb(al2 / 3, 255, 255, 255));
                c.drawCircle(ox, oy, rr, fill);
                line.setColor(Color.argb(al2, 255, 255, 255));
                c.drawCircle(ox, oy, rr, line);
                fill.setColor(Color.argb(al2, 255, 255, 255));
                c.drawCircle(ox + stickX * rr, oy + stickY * rr, rr * 0.45f, fill);
                continue;
            }
            boolean down = owner[i] >= 0;
            int t = tint(i);
            fill.setColor(down ? Color.argb(al2, Color.red(t), Color.green(t), Color.blue(t)) : Color.argb(al2 / 2, 30, 30, 30));
            line.setColor(Color.argb(al2, Color.red(t), Color.green(t), Color.blue(t)));
            if (wide(i)) {
                RectF rc = new RectF(x - rr * 1.4f, y - rr * 0.7f, x + rr * 1.4f, y + rr * 0.7f);
                c.drawRoundRect(rc, rr * 0.5f, rr * 0.5f, fill);
                c.drawRoundRect(rc, rr * 0.5f, rr * 0.5f, line);
            } else {
                c.drawCircle(x, y, rr, fill);
                c.drawCircle(x, y, rr, line);
            }
            text.setTextSize((i >= CU ? 13 : 15) * dp * Math.min(1.3f, sc[i] * gscale));
            text.setColor(down ? Color.argb(al2, 0, 0, 0) : Color.argb(al2, 255, 255, 255));
            c.drawText(LABELS[i], x, y - (text.ascent() + text.descent()) / 2, text);
        }
        if (editing) {
            text.setColor(Color.WHITE);
            text.setTextSize(16 * dp);
            String hint = "Drag a button to move it, pinch it with two fingers to resize"
                          + (snap ? " (snaps to the grid)" : "") + " - BACK or the icon when done";
            float maxW = getWidth() - 32 * dp, ty = 80 * dp;   // wrapped into lines that fit (portrait)
            StringBuilder ln = new StringBuilder();
            for (String w : hint.split(" ")) {
                String t = ln.length() == 0 ? w : ln + " " + w;
                if (ln.length() > 0 && text.measureText(t) > maxW) {
                    c.drawText(ln.toString(), getWidth() / 2f, ty, text);
                    ty += 22 * dp;
                    ln.setLength(0);
                }
                if (ln.length() == 0) ln.append(w); else { ln.setLength(0); ln.append(t); }
            }
            c.drawText(ln.toString(), getWidth() / 2f, ty, text);
        }
    }
}
