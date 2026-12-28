package com.hmbs.plantilla;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Burbuja flotante sobre otras apps (SYSTEM_ALERT_WINDOW).
 * Arrastrar para mover, tocar para abrir la app,
 * mantener presionada para quitarla.
 */
public class BubbleService extends Service {

    public static volatile boolean activa = false;

    private WindowManager wm;
    private TextView burbuja;
    private WindowManager.LayoutParams params;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (burbuja != null) return START_STICKY;
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Falta el permiso de mostrarse sobre otras apps",
                    Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        int size = (int) (64 * getResources().getDisplayMetrics().density);

        burbuja = new TextView(this);
        burbuja.setText("HM");
        burbuja.setTextColor(Color.WHITE);
        burbuja.setTextSize(20);
        burbuja.setGravity(Gravity.CENTER);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setShape(GradientDrawable.OVAL);
        fondo.setColor(Color.rgb(0, 121, 107));
        fondo.setStroke(4, Color.WHITE);
        burbuja.setBackground(fondo);
        burbuja.setElevation(12);

        int tipo = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(
                size, size, tipo,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 40;
        params.y = 240;

        burbuja.setOnTouchListener(new View.OnTouchListener() {
            private int inicioX, inicioY;
            private float toqueX, toqueY;
            private long bajada;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        inicioX = params.x;
                        inicioY = params.y;
                        toqueX = e.getRawX();
                        toqueY = e.getRawY();
                        bajada = System.currentTimeMillis();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = inicioX + (int) (e.getRawX() - toqueX);
                        params.y = inicioY + (int) (e.getRawY() - toqueY);
                        try { wm.updateViewLayout(burbuja, params); }
                        catch (Exception ignored) { }
                        return true;
                    case MotionEvent.ACTION_UP:
                        long dt = System.currentTimeMillis() - bajada;
                        float dx = e.getRawX() - toqueX;
                        float dy = e.getRawY() - toqueY;
                        if (dt > 700 && Math.hypot(dx, dy) < 30) {
                            Toast.makeText(BubbleService.this,
                                    "Burbuja quitada", Toast.LENGTH_SHORT).show();
                            stopSelf();
                        } else if (Math.hypot(dx, dy) < 30) {
                            Intent i = new Intent(BubbleService.this,
                                    MainActivity.class);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(i);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });

        try {
            wm.addView(burbuja, params);
            activa = true;
        } catch (Exception ex) {
            Toast.makeText(this, "No se pudo mostrar la burbuja: " + ex.getMessage(),
                    Toast.LENGTH_LONG).show();
            stopSelf();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        activa = false;
        if (wm != null && burbuja != null) {
            try { wm.removeView(burbuja); } catch (Exception ignored) { }
            burbuja = null;
        }
        super.onDestroy();
    }
}
