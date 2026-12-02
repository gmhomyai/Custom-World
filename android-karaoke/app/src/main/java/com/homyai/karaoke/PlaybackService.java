package com.homyai.karaoke;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

public class PlaybackService extends Service {
  public static final String CHANNEL_ID = "karaoke_playback";
  public static final String ACTION_PLAY = "com.homyai.karaoke.PLAY";
  public static final String ACTION_PAUSE = "com.homyai.karaoke.PAUSE";
  public static final String ACTION_NEXT = "com.homyai.karaoke.NEXT";
  public static final String ACTION_PREV = "com.homyai.karaoke.PREV";
  public static final String ACTION_STOP = "com.homyai.karaoke.STOP";
  public static final String ACTION_UPDATE = "com.homyai.karaoke.UPDATE";

  private static PlaybackService instance;
  private MediaSession mediaSession;
  private NotificationManager nm;
  private PowerManager.WakeLock wakeLock;
  private String title = "HOMYAI Karaoke";
  private String artist = "พร้อมเล่นเพลง";
  private Bitmap artwork;
  private boolean playing = false;

  public static PlaybackService getInstance() { return instance; }
  public static MediaSession getSession() { return instance == null ? null : instance.mediaSession; }

  @Override public void onCreate() {
    super.onCreate();
    instance = this;
    nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
    if (pm != null) wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HomyaiKaraoke:Playback");
    createChannel();
    mediaSession = new MediaSession(this, "HomyaiKaraoke");
    mediaSession.setCallback(new MediaSession.Callback() {
      @Override public void onPlay() { sendToWeb("play"); }
      @Override public void onPause() { sendToWeb("pause"); }
      @Override public void onSkipToNext() { sendToWeb("next"); }
      @Override public void onSkipToPrevious() { sendToWeb("previous"); }
      @Override public void onStop() { sendToWeb("pause"); stopForeground(true); stopSelf(); }
    });
    mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
    mediaSession.setActive(true);
    updatePlaybackState();
  }

  @Override public int onStartCommand(Intent intent, int flags, int startId) {
    String action = intent == null ? null : intent.getAction();
    if (ACTION_UPDATE.equals(action)) {
      if (intent.hasExtra("title")) title = intent.getStringExtra("title");
      if (intent.hasExtra("artist")) artist = intent.getStringExtra("artist");
      if (intent.hasExtra("playing")) playing = intent.getBooleanExtra("playing", playing);
      Bitmap art = intent.getParcelableExtra("artwork");
      if (art != null) artwork = art;
      updateMetadata();
      updatePlaybackState();
      startForeground(1, buildNotification());
    } else if (ACTION_PLAY.equals(action)) {
      sendToWeb("play");
    } else if (ACTION_PAUSE.equals(action)) {
      sendToWeb("pause");
    } else if (ACTION_NEXT.equals(action)) {
      sendToWeb("next");
    } else if (ACTION_PREV.equals(action)) {
      sendToWeb("previous");
    } else if (ACTION_STOP.equals(action)) {
      sendToWeb("pause");
      stopForeground(true);
      stopSelf();
    } else {
      startForeground(1, buildNotification());
    }
    return START_STICKY;
  }

  void sendToWeb(String cmd) {
    MainActivity a = MainActivity.getInstance();
    if (a != null) a.onMediaCommand(cmd);
  }

  void createChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Karaoke Playback", NotificationManager.IMPORTANCE_LOW);
      ch.setDescription("ควบคุมการเล่นเพลง");
      ch.setShowBadge(false);
      nm.createNotificationChannel(ch);
    }
  }

  void updateMetadata() {
    MediaMetadata.Builder b = new MediaMetadata.Builder()
      .putString(MediaMetadata.METADATA_KEY_TITLE, title)
      .putString(MediaMetadata.METADATA_KEY_ARTIST, artist);
    if (artwork != null) b.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork);
    mediaSession.setMetadata(b.build());
  }

  void updatePlaybackState() {
    long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE |
      PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP;
    PlaybackState state = new PlaybackState.Builder()
      .setActions(actions)
      .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
      .build();
    mediaSession.setPlaybackState(state);
  }

  Notification buildNotification() {
    Intent openIntent = new Intent(this, MainActivity.class);
    openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

    Notification.Action prev = action(android.R.drawable.ic_media_previous, "ก่อนหน้า", ACTION_PREV, 1);
    Notification.Action playPause = playing
      ? action(android.R.drawable.ic_media_pause, "หยุด", ACTION_PAUSE, 2)
      : action(android.R.drawable.ic_media_play, "เล่น", ACTION_PLAY, 2);
    Notification.Action next = action(android.R.drawable.ic_media_next, "ถัดไป", ACTION_NEXT, 3);

    Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
      ? new Notification.Builder(this, CHANNEL_ID)
      : new Notification.Builder(this);
    b.setSmallIcon(R.drawable.ic_launcher)
      .setContentTitle(title)
      .setContentText(artist)
      .setContentIntent(pi)
      .setOngoing(playing)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .addAction(prev).addAction(playPause).addAction(next)
      .setStyle(new Notification.MediaStyle().setMediaSession(mediaSession.getSessionToken()).setShowActionsInCompactView(0,1,2));
    if (artwork != null) b.setLargeIcon(artwork);
    return b.build();
  }

  Notification.Action action(int icon, String title, String action, int req) {
    Intent i = new Intent(this, PlaybackService.class).setAction(action);
    PendingIntent pi = PendingIntent.getService(this, req, i, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
    return new Notification.Action.Builder(icon, title, pi).build();
  }

  void updateWakeLock() {
    try {
      if (wakeLock == null) return;
      if (playing) { if (!wakeLock.isHeld()) wakeLock.acquire(10 * 60 * 60 * 1000L); }
      else if (wakeLock.isHeld()) wakeLock.release();
    } catch (Exception ignored) {}
  }

  public void update(String t, String a, boolean p, Bitmap art) {
    if (t != null) title = t;
    if (a != null) artist = a;
    playing = p;
    if (art != null) artwork = art;
    updateMetadata();
    updatePlaybackState();
    updateWakeLock();
    if (nm != null) nm.notify(1, buildNotification());
  }

  @Override public void onDestroy() {
    try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) {}
    if (mediaSession != null) { mediaSession.setActive(false); mediaSession.release(); }
    instance = null;
    super.onDestroy();
  }

  @Override public IBinder onBind(Intent intent) { return null; }
}
