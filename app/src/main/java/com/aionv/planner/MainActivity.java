package com.aionv.planner;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.widget.Toast;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public final class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private static final int SAVE_BACKUP = 2;
    private String pendingBackup;
    private ValueCallback<Uri[]> pendingFile;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        WebView view = new WebView(this);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView web, WebResourceRequest request) {
                return true;
            }
        });
        view.addJavascriptInterface(new Object() {
            @JavascriptInterface public void open() {
                runOnUiThread(() -> startActivity(new Intent(MainActivity.this, ProbeActivity.class)));
            }
        }, "CarProbe");
        view.addJavascriptInterface(new BackupWriter(), "TrackerFiles");
        view.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pendingFile != null) pendingFile.onReceiveValue(null);
                pendingFile = callback;
                Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                picker.putExtra(Intent.EXTRA_LOCAL_ONLY, true);
                picker.addCategory(Intent.CATEGORY_OPENABLE);
                picker.setType("*/*");
                try {
                    startActivityForResult(picker, PICK_FILE);
                } catch (android.content.ActivityNotFoundException unavailable) {
                    finishPicking(null);
                }
                return true;
            }
        });
        setContentView(view);
        view.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == SAVE_BACKUP) {
            final String snapshot = pendingBackup;
            pendingBackup = null;
            Uri uri = data == null ? null : data.getData();
            if (result != RESULT_OK || uri == null) {
                notifyUser("Backup cancelled.");
            } else if (snapshot == null || !"content".equals(uri.getScheme())) {
                notifyUser("Backup interrupted. Please export again.");
            } else {
                new Thread(() -> writeBackup(uri, snapshot)).start();
            }
        }
        if (request == PICK_FILE) finishPicking(WebChromeClient.FileChooserParams.parseResult(result, data));
    }

    private void finishPicking(Uri[] result) {
        if (pendingFile == null) return;
        pendingFile.onReceiveValue(result);
        pendingFile = null;
    }

    private void notifyUser(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show());
    }

    private void writeBackup(Uri uri, String snapshot) {
        try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
            if (output == null) throw new IOException();
            output.write(snapshot.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException failure) {
            notifyUser("Could not save backup. Export again to another folder.");
            return;
        }
        notifyUser("JSON backup saved.");
    }

    public final class BackupWriter {
        @JavascriptInterface public void save(String snapshot) {
            runOnUiThread(() -> {
                if (pendingBackup != null || isDestroyed()) return;
                pendingBackup = snapshot;
                Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                        .putExtra(Intent.EXTRA_TITLE, "Aion-V-" + System.currentTimeMillis() + ".json");
                try {
                    startActivityForResult(create, SAVE_BACKUP);
                } catch (android.content.ActivityNotFoundException unavailable) {
                    pendingBackup = null;
                    notifyUser("No file picker available.");
                }
            });
        }
    }
}
