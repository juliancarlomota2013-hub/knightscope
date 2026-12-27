package com.knightscope.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintManager;
import android.speech.tts.TextToSpeech;
import java.util.Locale;
import android.webkit.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayInputStream;

public class MainActivity extends Activity {
  private static final String HOST = "appassets.local";
  private WebView web;
  private ValueCallback<Uri[]> files;
  private TextToSpeech tts;
  private boolean ttsReady;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    tts = new TextToSpeech(this, status -> {
      if (status == TextToSpeech.SUCCESS) ttsReady = tts.setLanguage(new Locale("pt", "BR")) >= TextToSpeech.LANG_AVAILABLE;
    });
    web = new WebView(this);
    web.setBackgroundColor(0xff101010);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if (!HOST.equals(u.getHost())) return null;
        String name = u.getLastPathSegment();
        try {
          InputStream in = getAssets().open(name);
          return new WebResourceResponse(name.endsWith(".js") ? "text/javascript" : "text/html", "UTF-8", in);
        } catch (IOException e) {
          return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
        }
      }
      // Links externos abrem no navegador, nunca dentro do app.
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if (HOST.equals(u.getHost())) return false;
        if ("https".equals(u.getScheme())) startActivity(new Intent(Intent.ACTION_VIEW, u));
        return true;
      }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (files != null) files.onReceiveValue(null);
        files = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startActivityForResult(i, 1);
        return true;
      }
      @Override public boolean onJsAlert(WebView v, String url, String m, JsResult r) {
        new AlertDialog.Builder(MainActivity.this).setMessage(m).setPositiveButton("OK", (d, w) -> r.confirm()).setOnCancelListener(d -> r.cancel()).show();
        return true;
      }
      @Override public boolean onJsConfirm(WebView v, String url, String m, JsResult r) {
        new AlertDialog.Builder(MainActivity.this).setMessage(m).setPositiveButton("OK", (d, w) -> r.confirm())
            .setNegativeButton("Cancelar", (d, w) -> r.cancel()).setOnCancelListener(d -> r.cancel()).show();
        return true;
      }
    });
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface public void print() {
        runOnUiThread(() -> ((PrintManager) getSystemService(Context.PRINT_SERVICE))
            .print("KnightScope", web.createPrintDocumentAdapter("KnightScope"), null));
      }
      @JavascriptInterface public void speak(String text) {
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ks");
      }
      @JavascriptInterface public void stop() {
        if (ttsReady) tts.stop();
      }
    }, "KSAndroid");
    setContentView(web);
    web.loadUrl("https://" + HOST + "/index.html");
  }

  @Override protected void onDestroy() {
    if (tts != null) tts.shutdown();
    super.onDestroy();
  }

  @Override protected void onActivityResult(int req, int res, Intent data) {
    if (req != 1 || files == null) return;
    files.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
    files = null;
  }

  @Override public void onBackPressed() {
    web.evaluateJavascript("(function(){return !!(window.ksBack&&window.ksBack())})()",
        v -> { if (!"true".equals(v)) finish(); });
  }
}
