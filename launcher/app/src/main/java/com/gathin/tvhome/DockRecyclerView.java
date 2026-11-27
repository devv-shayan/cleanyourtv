package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

/**
 * The app grid. With mac_dock it clips its tiles a little inside the dock band's rounded ends and fades them out
 * toward those ends, so apps scroll in and out inside the dock instead of being cut off hard, and draws the focused
 * tile unfaded on top. Only the sides are clipped: magnified tiles still grow past the band. A fade, not a blur
 * (the launcher draws no blur). Without mac_dock the side inset is 0 and this is a plain RecyclerView.
 */
public class DockRecyclerView extends RecyclerView {
    /** Distance in from each side where tiles stop drawing; 0 turns the clip and fade off. */
    private float sideInsetPx;
    /** Width of the fade at each end. */
    private float fadePx;
    private final Paint fadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float shaderWidth = -1f;
    private LinearGradient leftFade, rightFade;

    public DockRecyclerView(Context context) { super(context); init(); }
    public DockRecyclerView(Context context, @Nullable AttributeSet attrs) { super(context, attrs); init(); }
    public DockRecyclerView(Context context, @Nullable AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); init(); }

    private void init() {
        fadePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    }

    void setSideInset(float insetPx, float fadeWidthPx) {
        sideInsetPx = insetPx;
        fadePx = fadeWidthPx;
        shaderWidth = -1f;
        invalidate();
    }

    /**
     * The band is drawn in onDraw (DockDecoration), before this; only the tiles drawn here are clipped and faded.
     * The middle of the row draws straight to the screen. Only the two narrow end strips go through an offscreen
     * layer for the fade, which keeps the GPU cost small enough for scrolling on a 2 GB box.
     */
    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (sideInsetPx <= 0f) {
            super.dispatchDraw(canvas);
            return;
        }
        float w = getWidth(), h = getHeight();
        float l = sideInsetPx, r = w - sideInsetPx;
        float f = Math.max(0f, Math.min(fadePx, (r - l) / 3f));
        // Middle: plain clip, no layer. Tiles may grow upward past the grid's top, so the clip is open vertically.
        int save = canvas.save();
        canvas.clipRect(l + f, -h, r - f, h * 2f);
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
        if (f <= 0f) return;
        if (shaderWidth != w) {
            // Opaque in the gradient = erased: fully erased at the clip edge, untouched f further in.
            leftFade = new LinearGradient(l, 0, l + f, 0, 0xFF000000, 0x00000000, Shader.TileMode.CLAMP);
            rightFade = new LinearGradient(r - f, 0, r, 0, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP);
            shaderWidth = w;
        }
        fadeStrip(canvas, l, l + f, h, leftFade);
        fadeStrip(canvas, r - f, r, h, rightFade);
        // The focused app is never faded: at the row's ends it sits in a fade strip, so draw it again on top.
        View focused = getFocusedChild();
        if (focused != null && (focused.getLeft() < l + f || focused.getRight() > r - f)) {
            int s2 = canvas.save();
            canvas.clipRect(l, -h, r, h * 2f);
            drawChild(canvas, focused, getDrawingTime());
            canvas.restoreToCount(s2);
        }
    }

    private void fadeStrip(Canvas canvas, float left, float right, float h, LinearGradient gradient) {
        int save = canvas.saveLayer(left, -h * 0.5f, right, h, null);
        canvas.clipRect(left, -h * 0.5f, right, h);
        super.dispatchDraw(canvas);
        fadePaint.setShader(gradient);
        canvas.drawRect(left, -h * 0.5f, right, h, fadePaint);
        canvas.restoreToCount(save);
    }
}
