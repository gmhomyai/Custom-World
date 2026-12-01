package com.homyai.karaoke;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
  static final String PREFS = "karaoke_prefs";
  static final String KEY_ONLINE = "online_url";
  static final String DEFAULT_LAN = "http://192.168.1.105:8787/karaoke-player/";
  static final String DEFAULT_ONLINE = "https://networking-cognitive-influenced-oriental.trycloudflare.com/karaoke-player/";
  static final String CONFIG_URL = "https://raw.githubusercontent.com/gmhomyai/Custom-World/main/karaoke-player/server-config.json";
  static final String DISCORD_URL = "https://discord.gg/PA9dAhxdXP";

  LinearLayout launcher;
  WebView webView;
  TextView txtOnlineUrl;
  SharedPreferences prefs;

  @Override protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_main);
    prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
    launcher = findViewById(R.id.launcher);
    webView = findViewById(R.id.webview);
    txtOnlineUrl = findViewById(R.id.txtOnlineUrl);

    setupWebView();
    updateOnlineLabel();

    findViewById(R.id.btnLan).setOnClickListener(v -> openUrl(getLanUrl()));
    findViewById(R.id.btnOnline).setOnClickListener(v -> openUrl(getOnlineUrl()));
    findViewById(R.id.btnSettings).setOnClickListener(v -> showSettings());
    findViewById(R.id.btnDiscord).setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_URL))));

    fetchRemoteConfig();
  }

  void setupWebView() {
    WebSettings s = webView.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setAllowFileAccess(true);
    s.setAllowContentAccess(true);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
    webView.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
        if (url == null) return false;
        if (url.startsWith("http://") || url.startsWith("https://")) { view.loadUrl(url); return true; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
        return true;
      }
    });
    webView.setWebChromeClient(new WebChromeClient());
  }

  String getLanUrl() { return DEFAULT_LAN; }
  String getOnlineUrl() { return prefs.getString(KEY_ONLINE, DEFAULT_ONLINE); }

  void updateOnlineLabel() {
    String url = getOnlineUrl();
    txtOnlineUrl.setText("ออนไลน์: " + url);
  }

  void openUrl(String url) {
    if (url == null || url.trim().isEmpty()) { Toast.makeText(this, "ยังไม่มี URL", Toast.LENGTH_SHORT).show(); return; }
    launcher.setVisibility(View.GONE);
    webView.setVisibility(View.VISIBLE);
    webView.loadUrl(url.trim());
  }

  void showSettings() {
    final EditText input = new EditText(this);
    input.setSingleLine(true);
    input.setText(getOnlineUrl());
    input.setSelection(input.getText().length());
    new AlertDialog.Builder(this)
      .setTitle("ตั้งค่า URL ออนไลน์")
      .setMessage("ใส่ลิงก์ tunnel ล่าสุด (คงที่ได้ถ้าอัปเดตจาก GitHub config)")
      .setView(input)
      .setPositiveButton("บันทึก", (d, w) -> {
        String val = input.getText().toString().trim();
        if (!val.isEmpty()) {
          prefs.edit().putString(KEY_ONLINE, val).apply();
          updateOnlineLabel();
          Toast.makeText(this, "บันทึก URL แล้ว", Toast.LENGTH_SHORT).show();
        }
      })
      .setNeutralButton("ดึงจาก GitHub", (d, w) -> fetchRemoteConfig())
      .setNegativeButton("ยกเลิก", null)
      .show();
  }

  void fetchRemoteConfig() {
    new Thread(() -> {
      try {
        HttpURLConnection c = (HttpURLConnection) new URL(CONFIG_URL).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setRequestProperty("Accept", "application/json");
        int status = c.getResponseCode();
        BufferedReader r = new BufferedReader(new InputStreamReader(status >= 200 && status < 300 ? c.getInputStream() : c.getErrorStream()));
        StringBuilder b = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) b.append(line);
        r.close();
        if (status < 200 || status >= 300) throw new Exception("HTTP " + status);
        JSONObject json = new JSONObject(b.toString());
        String online = json.optString("onlineUrl", "").trim();
        if (!online.isEmpty()) {
          prefs.edit().putString(KEY_ONLINE, online).apply();
          runOnUiThread(() -> { updateOnlineLabel(); Toast.makeText(this, "อัปเดต URL ออนไลน์จาก GitHub แล้ว", Toast.LENGTH_SHORT).show(); });
        }
      } catch (Exception e) {
        runOnUiThread(() -> Toast.makeText(this, "ดึง config ไม่สำเร็จ: " + e.getMessage(), Toast.LENGTH_SHORT).show());
      }
    }).start();
  }

  @Override public void onBackPressed() {
    if (webView.getVisibility() == View.VISIBLE && webView.canGoBack()) {
      webView.goBack();
      return;
    }
    if (webView.getVisibility() == View.VISIBLE) {
      webView.stopLoading();
      webView.loadUrl("about:blank");
      webView.setVisibility(View.GONE);
      launcher.setVisibility(View.VISIBLE);
      return;
    }
    super.onBackPressed();
  }
}
