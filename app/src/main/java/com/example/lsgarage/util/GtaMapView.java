package com.example.lsgarage.util;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Mapa dibujado a mano con Canvas, inspirado en la geografía de Los Santos.
 * Es un diseño propio (no usa mapas ni imágenes de Rockstar).
 * Dibuja: océano, costa, zonas, carreteras, rastro del recorrido y el auto con animación de pulso.
 */
public class GtaMapView extends View {

    private static final class Zone {
        final String name;
        final RectF rect;
        Zone(String name, float l, float t, float r, float b) {
            this.name = name;
            this.rect = new RectF(l, t, r, b);
        }
    }

    private static final List<Zone> ZONES = Arrays.asList(
            new Zone("VINEWOOD", 360, 130, 530, 280),
            new Zone("PALETO BAY", 430, 20, 580, 100),
            new Zone("DOWNTOWN", 400, 400, 540, 510),
            new Zone("MIRROR PARK", 620, 330, 790, 430),
            new Zone("DEL PERRO", 150, 500, 300, 640),
            new Zone("LSIA", 580, 680, 780, 800),
            new Zone("SANDY SHORES", 760, 540, 960, 660)
    );

    private static final Path LAND = new Path();
    private static final Path CAR_SHAPE = new Path();
    static {
        LAND.moveTo(300, 0);
        LAND.lineTo(1000, 0);
        LAND.lineTo(1000, 1000);
        LAND.lineTo(720, 1000);
        LAND.lineTo(600, 840);
        LAND.lineTo(430, 790);
        LAND.lineTo(330, 660);
        LAND.lineTo(230, 540);
        LAND.lineTo(150, 400);
        LAND.lineTo(230, 260);
        LAND.close();

        CAR_SHAPE.moveTo(0, -30);
        CAR_SHAPE.lineTo(22, 22);
        CAR_SHAPE.lineTo(0, 10);
        CAR_SHAPE.lineTo(-22, 22);
        CAR_SHAPE.close();
    }

    private final Paint oceanPaint = fill(Color.parseColor("#123447"));
    private final Paint landPaint = fill(Color.parseColor("#1E2E25"));
    private final Paint coastPaint = stroke(Color.parseColor("#5FA8D3"), 6f);
    private final Paint gridPaint = stroke(Color.parseColor("#2A3140"), 2f);
    private final Paint freewayPaint = stroke(Color.parseColor("#6B7385"), 22f);
    private final Paint streetPaint = stroke(Color.parseColor("#354D3E"), 9f);
    private final Paint zoneFill = fill(Color.parseColor("#33FFFFFF"));
    private final Paint zoneStroke = stroke(Color.parseColor("#8A919E"), 3f);
    private final Paint labelPaint = fill(Color.parseColor("#EDEFF2"));
    private final Paint trailPaint = stroke(Color.parseColor("#10B981"), 7f);
    private final Paint carPaint = fill(Color.parseColor("#00E676"));
    private final Paint carOutline = stroke(Color.parseColor("#0E0F12"), 4f);
    private final Paint pulsePaint = stroke(Color.parseColor("#10B981"), 5f);

    private final Path trailPath = new Path();
    private final List<PointF> trail = new ArrayList<>();
    private float carX = GeoMapper.DOWNTOWN_X;
    private float carY = GeoMapper.DOWNTOWN_Y;
    private float heading = 0f;
    private float pulse = 0f;
    private final ValueAnimator pulseAnim;

    public GtaMapView(Context context) { this(context, null); }

    public GtaMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        labelPaint.setTextSize(34f);
        labelPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);

        pulseAnim = ValueAnimator.ofFloat(0f, 1f);
        pulseAnim.setDuration(1400);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.addUpdateListener(a -> {
            pulse = (float) a.getAnimatedValue();
            invalidate();
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!pulseAnim.isStarted()) pulseAnim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        pulseAnim.cancel();
        super.onDetachedFromWindow();
    }

    /** Posición del auto en unidades del mapa y su rumbo en grados (0 = norte). */
    public void setCarPosition(float x, float y, float headingDeg) {
        carX = x;
        carY = y;
        heading = headingDeg;
        invalidate();
    }

    public void addTrailPoint(float x, float y) {
        trail.add(new PointF(x, y));
        if (trail.size() > 400) trail.remove(0);
        invalidate();
    }

    public void clearTrail() {
        trail.clear();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = Math.min(getWidth(), getHeight()) / GeoMapper.WORLD;
        float offX = (getWidth() - GeoMapper.WORLD * scale) / 2f;
        float offY = (getHeight() - GeoMapper.WORLD * scale) / 2f;

        canvas.save();
        canvas.translate(offX, offY);
        canvas.scale(scale, scale);

        // Océano y tierra
        canvas.drawRect(0, 0, GeoMapper.WORLD, GeoMapper.WORLD, oceanPaint);
        canvas.drawPath(LAND, landPaint);
        canvas.drawPath(LAND, coastPaint);

        // Cuadrícula
        for (float i = 0; i <= GeoMapper.WORLD; i += 100f) {
            canvas.drawLine(i, 0, i, GeoMapper.WORLD, gridPaint);
            canvas.drawLine(0, i, GeoMapper.WORLD, i, gridPaint);
        }

        // Carreteras principales y calles
        canvas.drawLine(150, 460, 1000, 460, freewayPaint);
        canvas.drawLine(460, 0, 460, 820, freewayPaint);
        canvas.drawLine(230, 260, 700, 260, streetPaint);
        canvas.drawLine(300, 640, 900, 620, streetPaint);
        canvas.drawLine(600, 120, 600, 620, streetPaint);
        canvas.drawLine(380, 300, 380, 600, streetPaint);

        // Zonas con nombre
        for (Zone z : ZONES) {
            canvas.drawRect(z.rect, zoneFill);
            canvas.drawRect(z.rect, zoneStroke);
            canvas.drawText(z.name, z.rect.left + 10, z.rect.top + 40, labelPaint);
        }

        // Rastro del recorrido
        if (trail.size() > 1) {
            trailPath.rewind();
            trailPath.moveTo(trail.get(0).x, trail.get(0).y);
            for (int i = 1; i < trail.size(); i++) {
                trailPath.lineTo(trail.get(i).x, trail.get(i).y);
            }
            canvas.drawPath(trailPath, trailPaint);
        }

        // Pulso animado alrededor del auto
        pulsePaint.setAlpha((int) (200 * (1f - pulse)));
        canvas.drawCircle(carX, carY, 30f + pulse * 60f, pulsePaint);

        // Marcador del auto con rumbo
        canvas.save();
        canvas.translate(carX, carY);
        canvas.rotate(heading);
        canvas.drawPath(CAR_SHAPE, carPaint);
        canvas.drawPath(CAR_SHAPE, carOutline);
        canvas.restore();

        canvas.restore();
    }

    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }

    private static Paint stroke(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }
}
