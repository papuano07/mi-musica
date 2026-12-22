package com.papuano.mimusica;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** Mantiene viva la app para que la música siga con la pantalla apagada. */
public class PlaybackService extends Service {
    static boolean running;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("musica", "Música", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "musica")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Mi Música")
                .setContentText("Toca para volver a la app")
                .setContentIntent(open)
                .build();
        startForeground(1, n);
        running = true;
        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent root) {
        stopSelf();
    }

    @Override
    public void onDestroy() {
        running = false;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
