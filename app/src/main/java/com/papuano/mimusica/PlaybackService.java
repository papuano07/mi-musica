package com.papuano.mimusica;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.KeyEvent;
import android.os.IBinder;

/** Mantiene viva la app para que la música siga con la pantalla apagada. */
public class PlaybackService extends Service {
    static boolean running;
    private static boolean playing = true;
    private static MediaSession session;

    static void setPlaying(boolean value) {
        playing = value;
        if (session == null) return;
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                        | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (session == null) {
            session = new MediaSession(this, "MiMusica");
            session.setCallback(new MediaSession.Callback() {
                @Override
                public boolean onMediaButtonEvent(Intent i) {
                    KeyEvent e = i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                    return e != null && Headset.handle(PlaybackService.this, e);
                }
                @Override public void onPlay() { Headset.send("play"); }
                @Override public void onPause() { Headset.send("pause"); }
                @Override public void onSkipToNext() { Headset.send("next"); }
                @Override public void onSkipToPrevious() { Headset.send("prev"); }
            });
            session.setActive(true);
            setPlaying(playing);
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("musica", "Música", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "musica")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Mi Música")
                .setContentText("Toca para volver a la app")
                .setContentIntent(open)
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()))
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
        if (session != null) {
            session.release();
            session = null;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
