package com.papuano.mimusica;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.util.Base64;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.KeyEvent;
import android.os.IBinder;

/** Mantiene viva la app para que la música siga con la pantalla apagada. */
public class PlaybackService extends Service {
    static boolean running;
    private static PlaybackService service;

    // Al desconectar los audífonos se pausa, para que no suene por el altavoz.
    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            Headset.send("pause");
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        service = this;
        registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }
    private static boolean playing = true;
    private static MediaSession session;

    private static String title = "Mi Música";
    private static String artist = "Mi Música";
    private static Bitmap cover;
    private static long position, duration;

    static void setSong(String name, String by, String art) {
        title = name;
        artist = by.isEmpty() ? "Mi Música" : by;
        cover = null;
        if (!art.isEmpty()) {
            byte[] bytes = Base64.decode(art, Base64.DEFAULT);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 512);
            o.inJustDecodeBounds = false;
            cover = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        }
        applyMetadata();
        if (service != null && session != null) {
            service.getSystemService(NotificationManager.class).notify(1, service.buildNotification());
        }
    }

    static void setProgress(long at, long total) {
        position = at;
        duration = total;
        applyMetadata();
        setPlaying(playing);
    }

    private static void applyMetadata() {
        if (session == null) return;
        MediaMetadata.Builder m = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, title)
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration);
        if (cover != null) m.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover);
        session.setMetadata(m.build());
    }

    static void setPlaying(boolean value) {
        playing = value;
        if (session == null) return;
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                        | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        position, playing ? 1f : 0f)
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
                @Override public void onSeekTo(long ms) { Headset.send("seek:" + ms); }
                @Override public void onPlay() { Headset.send("play"); }
                @Override public void onPause() { Headset.send("pause"); }
                @Override public void onSkipToNext() { Headset.send("next"); }
                @Override public void onSkipToPrevious() { Headset.send("prev"); }
            });
            session.setActive(true);
            applyMetadata();
            setPlaying(playing);
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("musica", "Música", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, buildNotification());
        running = true;
        return START_NOT_STICKY;
    }

    private Notification buildNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "musica")
                .setLargeIcon(cover)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(artist)
                .setContentIntent(open)
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()))
                .setOnlyAlertOnce(true)
                .build();
    }

    @Override
    public void onTaskRemoved(Intent root) {
        stopSelf();
    }

    @Override
    public void onDestroy() {
        running = false;
        service = null;
        unregisterReceiver(unplugged);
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
