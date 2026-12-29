package com.phoneos.app;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.Color;
import android.graphics.Typeface;
import java.util.*;

public class MainActivity extends Activity {
    LinearLayout root, top, content, toolbar;
    EditText address;
    WebView web;
    TextView status;
    final int PICK_FILES = 42;

    int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(16,24,39));
        getWindow().setNavigationBarColor(Color.rgb(16,24,39));
        showHome();
    }

    TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    Button button(String label) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(48,68,101)));
        return b;
    }

    void base(String title) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.setBackgroundColor(Color.rgb(16,24,39));
        setContentView(root);
        TextView heading = text("📱  PhoneOS  /  " + title, 21, Color.WHITE);
        heading.setTypeface(null, Typeface.BOLD);
        root.addView(heading, new LinearLayout.LayoutParams(-1, dp(54)));
    }

    void showHome() {
        base("Главный экран");
        TextView intro = text("Твоя Android-платформа", 17, Color.LTGRAY);
        root.addView(intro);
        addHomeButton("🌐  Браузер", this::showBrowser);
        addHomeButton("📁  Файлы", this::showFiles);
        addHomeButton("⬇️  Загрузки", this::showDownloads);
        TextView note = text("PhoneOS 0.1 • ранняя Android-версия", 13, Color.GRAY);
        root.addView(note);
    }

    void addHomeButton(String label, Runnable action) {
        Button b = button(label);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(64));
        p.setMargins(0, dp(10), 0, dp(4));
        root.addView(b, p);
        b.setOnClickListener(v -> action.run());
    }

    void showBrowser() {
        base("Браузер");
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(Color.LTGRAY);
        address.setHint("Поиск или адрес сайта");
        address.setText("https://www.google.com");
        address.setPadding(dp(10), 0, dp(10), 0);
        address.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(100,130,190)));
        bar.addView(address, new LinearLayout.LayoutParams(0, dp(50), 1));
        Button go = button("Перейти");
        bar.addView(go);
        root.addView(bar);
        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        Button back = button("‹");
        Button forward = button("›");
        Button reload = button("↻");
        Button home = button("⌂");
        for (Button x : new Button[]{back, forward, reload, home}) toolbar.addView(x, new LinearLayout.LayoutParams(0, dp(46), 1));
        root.addView(toolbar);
        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        web.setWebViewClient(new WebViewClient());
        web.setDownloadListener((url, ua, disposition, mime, length) -> download(url, disposition, mime));
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        go.setOnClickListener(v -> navigate());
        address.setOnEditorActionListener((v, actionId, event) -> { navigate(); return true; });
        back.setOnClickListener(v -> { if(web.canGoBack()) web.goBack(); });
        forward.setOnClickListener(v -> { if(web.canGoForward()) web.goForward(); });
        reload.setOnClickListener(v -> web.reload());
        home.setOnClickListener(v -> web.loadUrl("https://www.google.com"));
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) { address.setText(url); }
        });
        web.loadUrl("https://www.google.com");
    }

    void navigate() {
        String q = address.getText().toString().trim();
        if(q.isEmpty()) return;
        String url;
        if(q.matches("(?i)^https?://.*")) url = q;
        else if(q.contains(".") && !q.contains(" ")) url = "https://" + q;
        else url = "https://www.google.com/search?q=" + Uri.encode(q);
        web.loadUrl(url);
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(), 0);
    }

    void download(String url, String disposition, String mime) {
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setTitle(URLUtil.guessFileName(url, disposition, mime));
            req.setDescription("PhoneOS: загрузка файла");
            req.setAllowedOverMetered(true);
            req.setAllowedOverRoaming(false);
            DownloadManager dm = (DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            dm.enqueue(req);
            Toast.makeText(this, "Загрузка началась. Проверь «Загрузки».", Toast.LENGTH_LONG).show();
        } catch(Exception e) {
            Toast.makeText(this, "Не удалось начать загрузку: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    void showFiles() {
        base("Файлы");
        TextView info = text("Android не разрешает приложениям просматривать весь телефон без выбора пользователя. Выбери файлы или папку, к которым дать доступ.", 15, Color.LTGRAY);
        root.addView(info);
        addHomeButton("Выбрать файлы", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*"); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, PICK_FILES);
        });
        addHomeButton("Открыть папку загрузок", () -> {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, "*/*");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i); } catch(Exception e) { showDownloads(); }
        });
        addHomeButton("← На главный экран", this::showHome);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if(requestCode == PICK_FILES && resultCode == RESULT_OK && data != null) {
            ArrayList<Uri> uris = new ArrayList<>();
            if(data.getClipData() != null) {
                for(int i=0;i<data.getClipData().getItemCount();i++) uris.add(data.getClipData().getItemAt(i).getUri());
            } else if(data.getData()!=null) uris.add(data.getData());
            base("Выбранные файлы");
            for(Uri uri: uris) {
                String name = uri.getLastPathSegment();
                try(android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
                    if(c != null && c.moveToFirst()) {
                        int ix = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                        if(ix >= 0) name = c.getString(ix);
                    }
                } catch(Exception ignored) {}
                TextView t = text("📄  " + name, 15, Color.WHITE);
                root.addView(t, new LinearLayout.LayoutParams(-1, dp(48)));
            }
            addHomeButton("← К файлам", this::showFiles);
        }
    }

    void showDownloads() {
        base("Загрузки");
        TextView t = text("Загрузки выполняются системным менеджером Android. Открой уведомление о завершении загрузки или папку Downloads в приложении «Файлы».", 16, Color.LTGRAY);
        root.addView(t);
        addHomeButton("Открыть загрузки", () -> {
            Intent i = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
            try { startActivity(i); } catch(Exception e) { Toast.makeText(this, "Открой папку Downloads в системном приложении «Файлы».", Toast.LENGTH_LONG).show(); }
        });
        addHomeButton("← На главный экран", this::showHome);
    }

    @Override public void onBackPressed() {
        if(web != null && web.canGoBack()) web.goBack();
        else showHome();
    }
}
