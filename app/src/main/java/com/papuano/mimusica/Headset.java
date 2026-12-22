package com.papuano.mimusica;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import java.util.function.Consumer;

/** Cuenta los toques del botón de los audífonos: 1-2 pausa, 3 siguiente, 4 sube volumen, 5 anterior. */
final class Headset {
    static Consumer<String> player;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static int clicks;
    private static AudioManager audio;

    private static final Runnable finish = () -> {
        int n = clicks;
        clicks = 0;
        if (n <= 2) send("toggle");
        else if (n == 3) send("next");
        else if (n == 4) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
        else send("prev");
    };

    static void send(String command) {
        if (player != null) player.accept(command);
    }

    static boolean handle(Context context, KeyEvent e) {
        int key = e.getKeyCode();
        boolean button = key == KeyEvent.KEYCODE_HEADSETHOOK || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        String direct = key == KeyEvent.KEYCODE_MEDIA_NEXT ? "next"
                : key == KeyEvent.KEYCODE_MEDIA_PREVIOUS ? "prev"
                : key == KeyEvent.KEYCODE_MEDIA_PLAY ? "play"
                : key == KeyEvent.KEYCODE_MEDIA_PAUSE ? "pause" : null;
        if (!button && direct == null) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return true;
        if (direct != null) {
            send(direct);
        } else {
            audio = context.getApplicationContext().getSystemService(AudioManager.class);
            clicks++;
            handler.removeCallbacks(finish);
            handler.postDelayed(finish, 600);
        }
        return true;
    }
}
