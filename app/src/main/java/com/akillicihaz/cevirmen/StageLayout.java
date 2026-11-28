package com.akillicihaz.cevirmen;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Ana ekran: beyaz zemin, ortadan geçen gri "S" kıvrımı, iki bayrak butonu,
 * altyazılar ve sağ altta ayarlar ikonu. Kıvrım çeviri/konuşma sırasında
 * nefes alıp verir gibi kalınlaşıp incelir.
 */
@SuppressLint("ViewConstructor")
final class StageLayout extends ViewGroup {

    private static final float BREATH_PERIOD_MS = 2400f;
    private static final float RING_PERIOD_MS = 1100f;

    private final FlagButton topFlag, bottomFlag;
    private final TextView topCaption, bottomCaption;
    private final View gear;

    private final Path curve = new Path();
    private final Paint halo = stroke(), mid = stroke(), core = stroke(), ring = stroke();

    private int insetL, insetT, insetR, insetB;

    // animasyon durumu
    private boolean breathing;
    private float intensity;      // 0..1, nefesin genliği (yumuşak açılıp kapanır)
    private float phase;          // nefes fazı (radyan)
    private View recordingTarget; // kayıt halkası çizilecek bayrak
    private float ringPhase;
    private long lastFrame;

    StageLayout(Context c, FlagButton topFlag, FlagButton bottomFlag,
                TextView topCaption, TextView bottomCaption, View gear) {
        super(c);
        this.topFlag = topFlag;
        this.bottomFlag = bottomFlag;
        this.topCaption = topCaption;
        this.bottomCaption = bottomCaption;
        this.gear = gear;
        setWillNotDraw(false);
        setBackgroundColor(0xFFFFFFFF);
        setClipChildren(false);
        addView(topCaption);
        addView(bottomCaption);
        addView(topFlag);
        addView(bottomFlag);
        addView(gear);

        halo.setColor(0xFFF0F0F0);
        mid.setColor(0xFFDDDDDD);
        ring.setColor(0xFF9A9A9A);

        setOnApplyWindowInsetsListener((v, insets) -> {
            int[] i = SystemBars.insets(insets, false);
            insetL = i[0];
            insetT = i[1];
            insetR = i[2];
            insetB = i[3];
            requestLayout();
            return insets;
        });
    }

    // ------------------------------------------------------------------ durum

    void setBreathing(boolean on) {
        if (on && !breathing && intensity < 0.05f) phase = 0f; // nefese incecikten başla
        breathing = on;
        kick();
    }

    void setRecording(View flag) {
        recordingTarget = flag;
        ringPhase = 0f;
        kick();
    }

    void nudgeGear() {
        gear.animate().rotationBy(120f).setDuration(450).start();
    }

    private void kick() {
        lastFrame = 0;
        postInvalidateOnAnimation();
    }

    // ------------------------------------------------------------------ yerleşim

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float contentTop() { return insetT; }
    private float contentHeight() { return getHeight() - insetT - insetB; }
    private float centerY() { return contentTop() + contentHeight() * 0.5f; }
    private float flagRadius() {
        return Math.min(getWidth() * 0.20f, contentHeight() * 0.115f);
    }
    private float topFlagCx() { return getWidth() * 0.43f; }
    private float topFlagCy() { return contentTop() + contentHeight() * 0.25f; }
    private float bottomFlagCx() { return getWidth() * 0.57f; }
    private float bottomFlagCy() { return contentTop() + contentHeight() * 0.75f; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        if (w == 0 || h == 0) return;
        int ch = h - insetT - insetB;
        int d = Math.round(2 * Math.min(w * 0.20f, ch * 0.115f));
        int flagSpec = MeasureSpec.makeMeasureSpec(d, MeasureSpec.EXACTLY);
        topFlag.measure(flagSpec, flagSpec);
        bottomFlag.measure(flagSpec, flagSpec);
        int g = Math.round(dp(52));
        int gSpec = MeasureSpec.makeMeasureSpec(g, MeasureSpec.EXACTLY);
        gear.measure(gSpec, gSpec);

        int[] tb = topCaptionBox(w, h), bb = bottomCaptionBox(w, h);
        topCaption.measure(exact(tb[2] - tb[0]), exact(tb[3] - tb[1]));
        bottomCaption.measure(exact(bb[2] - bb[0]), exact(bb[3] - bb[1]));
    }

    private static int exact(int size) {
        return MeasureSpec.makeMeasureSpec(Math.max(0, size), MeasureSpec.EXACTLY);
    }

    /** Üst bayrağın altı ile kıvrımın orta kısmı arasındaki alan. */
    private int[] topCaptionBox(int w, int h) {
        float ch = h - insetT - insetB;
        float r = Math.min(w * 0.20f, ch * 0.115f);
        int top = Math.round(insetT + ch * 0.25f + r + dp(14));
        int bottom = Math.round(insetT + ch * 0.5f - dp(30));
        return new int[]{Math.round(w * 0.07f), top, Math.round(w * 0.63f), Math.max(top, bottom)};
    }

    /** Kıvrımın orta kısmı ile alt bayrağın üstü arasındaki alan (üsttekinin simetriği). */
    private int[] bottomCaptionBox(int w, int h) {
        float ch = h - insetT - insetB;
        float r = Math.min(w * 0.20f, ch * 0.115f);
        int top = Math.round(insetT + ch * 0.5f + dp(30));
        int bottom = Math.round(insetT + ch * 0.75f - r - dp(14));
        return new int[]{Math.round(w * 0.37f), top, Math.round(w * 0.93f), Math.max(top, bottom)};
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        place(topFlag, topFlagCx(), topFlagCy());
        place(bottomFlag, bottomFlagCx(), bottomFlagCy());
        int[] tb = topCaptionBox(w, h), bb = bottomCaptionBox(w, h);
        topCaption.layout(tb[0], tb[1], tb[2], tb[3]);
        bottomCaption.layout(bb[0], bb[1], bb[2], bb[3]);
        int g = gear.getMeasuredWidth();
        int gx = Math.round(w - insetR - dp(14) - g), gy = Math.round(h - insetB - dp(14) - g);
        gear.layout(gx, gy, gx + g, gy + g);
        buildCurve(w, h);
    }

    private static void place(View v, float cx, float cy) {
        int s = v.getMeasuredWidth();
        int x = Math.round(cx - s / 2f), y = Math.round(cy - s / 2f);
        v.layout(x, y, x + s, y + s);
    }

    /** Sağ üstten inip ortada yatay geçen, sol alta inen nokta simetrik S kıvrımı. */
    private void buildCurve(int w, int h) {
        float ch = h - insetT - insetB, cy = insetT + ch * 0.5f;
        curve.reset();
        curve.moveTo(w * 0.86f, -h * 0.03f);
        curve.cubicTo(w * 0.86f, cy - ch * 0.10f, w * 0.74f, cy, w * 0.50f, cy);
        curve.cubicTo(w * 0.26f, cy, w * 0.14f, cy + ch * 0.10f, w * 0.14f, h * 1.03f);

        int[] colors = {0xFFBDBDBD, 0xFF6F6F6F, 0xFFBDBDBD};
        float[] pos = {0f, 0.5f, 1f};
        core.setShader(new LinearGradient(w * 0.86f, 0, w * 0.14f, h, colors, pos, Shader.TileMode.CLAMP));
    }

    // ------------------------------------------------------------------ çizim

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 16f : Math.min(50f, now - lastFrame);
        lastFrame = now;

        float target = breathing ? 1f : 0f;
        intensity += (target - intensity) * Math.min(1f, dt / 260f);
        if (Math.abs(target - intensity) < 0.002f) intensity = target;
        if (intensity > 0f || breathing) {
            phase += (float) (2 * Math.PI * dt / BREATH_PERIOD_MS);
            if (phase > 2 * Math.PI * 1000) phase = 0f;
        }
        float breath = (float) ((1 - Math.cos(phase)) / 2); // 0 → 1 → 0
        float k = intensity * breath;

        float base = dp(5f);
        float coreW = base + dp(14f) * k;
        halo.setStrokeWidth(coreW + dp(16f) + dp(20f) * k);
        mid.setStrokeWidth(coreW + dp(6f) + dp(7f) * k);
        core.setStrokeWidth(coreW);
        halo.setAlpha(Math.round(255 * (0.75f + 0.25f * k)));
        c.drawPath(curve, halo);
        c.drawPath(curve, mid);
        c.drawPath(curve, core);

        boolean animating = intensity > 0f || breathing;

        if (recordingTarget != null) {
            ringPhase += (float) (2 * Math.PI * dt / RING_PERIOD_MS);
            float p = (float) ((1 - Math.cos(ringPhase)) / 2);
            float cx = (recordingTarget.getLeft() + recordingTarget.getRight()) / 2f;
            float cyy = (recordingTarget.getTop() + recordingTarget.getBottom()) / 2f;
            float r = recordingTarget.getWidth() / 2f;
            ring.setStrokeWidth(dp(3f));
            ring.setAlpha(Math.round(255 * (0.75f - 0.45f * p)));
            c.drawCircle(cx, cyy, r + dp(9f) + dp(10f) * p, ring);
            ring.setStrokeWidth(dp(1.5f));
            ring.setAlpha(Math.round(255 * 0.35f * (1 - p)));
            c.drawCircle(cx, cyy, r + dp(24f) + dp(14f) * p, ring);
            animating = true;
        }

        if (animating) postInvalidateOnAnimation();
        else lastFrame = 0;
    }

    private static Paint stroke() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }
}
