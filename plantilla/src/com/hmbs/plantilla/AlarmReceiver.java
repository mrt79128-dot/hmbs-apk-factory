package com.hmbs.plantilla;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Alarma: notificacion + vibracion cuando llega la hora. */
public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) {
            long[] patron = {0, 600, 250, 600, 250, 900};
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createWaveform(patron, -1));
            } else {
                v.vibrate(patron, -1);
            }
        }
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String canal = "hmbs_alarma";
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    canal, "Alarma", NotificationManager.IMPORTANCE_HIGH));
        }
        Intent abrir = new Intent(ctx, MainActivity.class);
        abrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 1, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, canal)
                : new Notification.Builder(ctx);
        b.setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("¡Alarma!")
                .setContentText("Es la hora programada")
                .setContentIntent(pi)
                .setAutoCancel(true);
        try { nm.notify(42, b.build()); } catch (Exception ignored) { }
    }
}
