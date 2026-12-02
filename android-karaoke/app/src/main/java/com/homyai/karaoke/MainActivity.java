package com.homyai.karaoke;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
  static final String APP_URL = "https://karaoke.homyai.party/karaoke-player/mobile.html";
  private static MainActivity instance;
  WebView webView;
  boolean playing = false;

  public static MainActivity getInstance() { return instance; }

  @Override protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    instance = this;
    setContentView(R.layout.activity_main);
    webView = findViewById(R.id.webview);

    WebSettings s = webView.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setAllowFileAccess(true);
    s.setAllowContentAccess(true);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
    s.setCacheMode(WebSettings.LOAD_DEFAULT);

    webView.addJavascriptInterface(new MediaBridge(), "AndroidMedia");

    webView.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
        if (url == null) return false;
        if (url.startsWith("http://") || url.startsWith("https://")) { view.loadUrl(url); return true; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
        return true;
      }
      @Override public void onPageFinished(WebView view, String url) {
        injectBridge();
      }
    });
    webView.setWebChromeClient(new WebChromeClient());

    requestNotifPermission();
    startPlaybackService();

    if (savedInstanceState != null) webView.restoreState(savedInstanceState);
    else webView.loadUrl(APP_URL);
  }

  void requestNotifPermission() {
    if (Build.VERSION.SDK_INT >= 33) {
      if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1001);
      }
    }
  }

  void startPlaybackService() {
    Intent i = new Intent(this, PlaybackService.class).setAction(PlaybackService.ACTION_UPDATE);
    i.putExtra("title", "HOMYAI Karaoke");
    i.putExtra("artist", "พร้อมเล่นเพลง");
    i.putExtra("playing", false);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
    else startService(i);
  }

  public void onMediaCommand(String cmd) {
    if (webView == null) return;
    webView.post(() -> webView.evaluateJavascript("window.__androidMediaCommand && window.__androidMediaCommand('" + cmd + "')", null));
  }

  void injectBridge() {
    String js = "(function(){if(window.__androidBridgeInstalled)return;window.__androidBridgeInstalled=true;" +
      "function send(){try{var s=window.__karaokeMediaState||{};if(window.AndroidMedia)AndroidMedia.update(String(s.title||'HOMYAI Karaoke'),String(s.artist||''),!!s.playing,String(s.artwork||''));}catch(e){}}"+
      "window.__karaokeSetMediaState=function(s){window.__karaokeMediaState=s||{};send();};"+
      "window.__androidMediaCommand=function(cmd){try{if(typeof window.__karaokeMediaCommand==='function'){window.__karaokeMediaCommand(cmd);}else{if(cmd==='next'&&document.getElementById('ctrlNext'))document.getElementById('ctrlNext').click();if(cmd==='previous'&&document.getElementById('ctrlPrev'))document.getElementById('ctrlPrev').click();if(cmd==='pause'||cmd==='play'){var b=document.getElementById('ctrlPlay');if(b)b.click();}}}catch(e){}};"+
      "setInterval(send,2000);})();";
    webView.evaluateJavascript(js, null);
  }

  class MediaBridge {
    @JavascriptInterface
    public void update(String title, String artist, boolean isPlaying, String artworkUrl) {
      playing = isPlaying;
      Intent i = new Intent(MainActivity.this, PlaybackService.class).setAction(PlaybackService.ACTION_UPDATE);
      i.putExtra("title", title == null || title.isEmpty() ? "HOMYAI Karaoke" : title);
      i.putExtra("artist", artist == null ? "" : artist);
      i.putExtra("playing", isPlaying);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
      else startService(i);
      if (artworkUrl != null && artworkUrl.startsWith("http")) fetchArtwork(title, artist, isPlaying, artworkUrl);
    }
  }

  void fetchArtwork(String title, String artist, boolean isPlaying, String artworkUrl) {
    new Thread(() -> {
      try {
        HttpURLConnection c = (HttpURLConnection) new URL(artworkUrl).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        InputStream in = c.getInputStream();
        Bitmap bmp = BitmapFactory.decodeStream(in);
        in.close();
        if (bmp != null) {
          Intent i = new Intent(MainActivity.this, PlaybackService.class).setAction(PlaybackService.ACTION_UPDATE);
          i.putExtra("title", title);
          i.putExtra("artist", artist);
          i.putExtra("playing", isPlaying);
          i.putExtra("artwork", bmp);
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
          else startService(i);
        }
      } catch (Exception ignored) {}
    }).start();
  }

  @Override public void onUserLeaveHint() {
    super.onUserLeaveHint();
    enterPipIfSupported();
  }

  void enterPipIfSupported() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      try {
        PictureInPictureParams params = new PictureInPictureParams.Builder()
          .setAspectRatio(new Rational(16, 9))
          .build();
        enterPictureInPictureMode(params);
      } catch (Exception ignored) {}
    }
  }

  @Override protected void onPause() {
    boolean inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
    super.onPause();
    // Keep WebView media/timers alive for background playback
    if (webView != null && !inPip) {
      try { webView.onResume(); } catch (Exception ignored) {}
      try { webView.dispatchWindowVisibilityChanged(android.view.View.VISIBLE); } catch (Exception ignored) {}
    }
  }

  @Override protected void onStop() {
    super.onStop();
    if (webView != null) {
      try { webView.onResume(); } catch (Exception ignored) {}
      try { webView.dispatchWindowVisibilityChanged(android.view.View.VISIBLE); } catch (Exception ignored) {}
    }
  }

  @Override protected void onResume() {
    super.onResume();
    if (webView != null) webView.onResume();
  }

  @Override public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
  }

  @Override protected void onSaveInstanceState(Bundle outState) {
    super.onSaveInstanceState(outState);
    if (webView != null) webView.saveState(outState);
  }

  @Override public void onBackPressed() {
    if (webView != null && webView.canGoBack()) { webView.goBack(); return; }
    super.onBackPressed();
  }

  @Override protected void onDestroy() {
    instance = null;
    super.onDestroy();
  }
}
