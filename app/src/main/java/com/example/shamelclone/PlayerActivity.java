package com.example.shamelclone;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

/** Full-screen player with error recovery and channel up/down support. */
public class PlayerActivity extends Activity {
    /** Hand-off from MainActivity (avoids serialising a large playlist). */
    static List<Channel> queue = new ArrayList<>();
    static int startIndex = 0;

    private static final int MAX_RETRIES = 3;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView title, message;
    private int index, retries;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        index = state != null ? state.getInt("index", startIndex) : startIndex;
        if (queue.isEmpty()) { finish(); return; }
        index = Math.max(0, Math.min(index, queue.size() - 1));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        playerView = new PlayerView(this);
        playerView.setKeepScreenOn(true);
        root.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        title = overlay(16, Gravity.TOP | Gravity.START);
        message = overlay(18, Gravity.CENTER);
        message.setVisibility(View.GONE);
        root.addView(title);
        root.addView(message);
        setContentView(root);
    }

    private TextView overlay(int sp, int gravity) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(sp);
        t.setBackgroundColor(0x99000000);
        t.setPadding(24, 12, 24, 12);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, gravity);
        lp.setMargins(24, 24, 24, 24);
        t.setLayoutParams(lp);
        return t;
    }

    @Override protected void onStart() {
        super.onStart();
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android 11) ShamelProject/1.1")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(15000);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .build();
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException error) { handleError(error); }
            @Override public void onPlaybackStateChanged(int s) {
                if (s == Player.STATE_READY) { retries = 0; message.setVisibility(View.GONE); }
                else if (s == Player.STATE_BUFFERING) showMessage("جارٍ التحميل…");
            }
        });
        play();
    }

    private void play() {
        Channel c = queue.get(index);
        title.setText(c.name);
        retries = 0;
        player.setMediaItem(MediaItem.fromUri(c.url));
        player.prepare();
        player.setPlayWhenReady(true);
    }

    private void handleError(PlaybackException error) {
        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            player.seekToDefaultPosition();
            player.prepare();
            return;
        }
        if (retries < MAX_RETRIES) {
            retries++;
            showMessage("انقطع البث — إعادة المحاولة (" + retries + "/" + MAX_RETRIES + ")");
            handler.postDelayed(() -> { if (player != null) { player.prepare(); } }, 3000);
        } else {
            showMessage("تعذّر تشغيل هذه القناة. جرّب قناة أخرى (CH+ / CH-) أو ارجع للقائمة.");
        }
    }

    private void showMessage(String text) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
    }

    private void step(int delta) {
        index = (index + delta + queue.size()) % queue.size();
        if (player != null) play();
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                step(1); return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                step(-1); return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("index", index);
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        if (player != null) { player.release(); player = null; }
        playerView.setPlayer(null);
    }
}
