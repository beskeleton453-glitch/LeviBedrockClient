package com.leviclient.bedrock.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

public class EspOverlayView extends View {
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint radarBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint radarDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public volatile boolean showEsp = false;
    public volatile boolean showNameTag = false;
    public volatile boolean showMinimap = false;

    public EspOverlayView(Context context) {
        super(context);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(3f);
        boxPaint.setColor(Color.parseColor("#A855F7"));

        textPaint.setColor(Color.parseColor("#38BDF8"));
        textPaint.setTextSize(26f);
        textPaint.setShadowLayer(4f, 1f, 1f, Color.BLACK);

        radarBgPaint.setColor(Color.argb(140, 15, 11, 28));
        radarBgPaint.setStyle(Paint.Style.FILL);

        radarDotPaint.setColor(Color.parseColor("#EF4444"));
        radarDotPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!showEsp && !showNameTag && !showMinimap) return;

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        double yawRad = Math.toRadians(EspState.localYaw);
        double pitchRad = Math.toRadians(EspState.localPitch);
        double fovRad = Math.toRadians(70.0);
        double focal = (w / 2.0) / Math.tan(fovRad / 2.0);

        // Minimap Radar (top-left)
        float radarCx = 130f;
        float radarCy = 160f;
        float radarR = 85f;
        if (showMinimap) {
            canvas.drawCircle(radarCx, radarCy, radarR, radarBgPaint);
            canvas.drawCircle(radarCx, radarCy, radarR, boxPaint);
            radarDotPaint.setColor(Color.parseColor("#10B981"));
            canvas.drawCircle(radarCx, radarCy, 6f, radarDotPaint);
            radarDotPaint.setColor(Color.parseColor("#EF4444"));
        }

        for (EspState.TrackedPlayer p : EspState.players.values()) {
            float dx = p.x - EspState.localX;
            float dy = (p.y + 0.9f) - (EspState.localY + 1.62f);
            float dz = p.z - EspState.localZ;
            float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist > 64f || dist < 0.3f) continue;

            if (showMinimap) {
                double rx = dx * Math.cos(yawRad) + dz * Math.sin(yawRad);
                double rz = -dx * Math.sin(yawRad) + dz * Math.cos(yawRad);
                float mx = radarCx + (float) (rx * 1.3);
                float my = radarCy - (float) (rz * 1.3);
                float md = (float) Math.hypot(mx - radarCx, my - radarCy);
                if (md < radarR - 6f) {
                    canvas.drawCircle(mx, my, 5f, radarDotPaint);
                }
            }

            if (showEsp || showNameTag) {
                // Minecraft Bedrock yaw=0 faces +Z, yaw=90 faces -X
                double forwardX = -Math.sin(yawRad);
                double forwardZ = Math.cos(yawRad);
                double rightX = -Math.cos(yawRad);
                double rightZ = -Math.sin(yawRad);

                double camX = dx * rightX + dz * rightZ;
                double camZ0 = dx * forwardX + dz * forwardZ;
                double camY = dy * Math.cos(pitchRad) - camZ0 * Math.sin(pitchRad);
                double camZ = dy * Math.sin(pitchRad) + camZ0 * Math.cos(pitchRad);

                if (camZ <= 0.4) continue;

                float sx = (float) (w / 2.0 + (camX / camZ) * focal);
                float sy = (float) (h / 2.0 - (camY / camZ) * focal);

                float boxH = (float) ((1.8 / camZ) * focal);
                float boxW = boxH * 0.55f;

                if (showEsp) {
                    canvas.drawRect(sx - boxW / 2f, sy - boxH / 2f, sx + boxW / 2f, sy + boxH / 2f, boxPaint);
                }
                if (showNameTag) {
                    String label = p.name + " [" + Math.round(dist) + "m]";
                    canvas.drawText(label, sx - boxW / 2f, sy - boxH / 2f - 8f, textPaint);
                }
            }
        }
    }
}
