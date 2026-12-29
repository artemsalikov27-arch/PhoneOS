package com.phoneos.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQUEST_PICK_TREE = 101;
    private static final int REQUEST_PICK_FILES = 102;
    private static final int REQUEST_WEB_FILE = 103;
    private static final String PREFERENCES = "phoneos";
    private static final String TREE_URI_KEY = "files_tree_uri";

    private static final int BACKGROUND = Color.rgb(16, 24, 39);
    private static final int BUTTON_COLOR = Color.rgb(48, 68, 101);
    private static final int ACCENT = Color.rgb(114, 149, 255);

    private LinearLayout root;
    private LinearLayout page;
    private EditText address;
    private TextView browserStatus;
    private ProgressBar browserProgress;
    private WebView web;
    private ValueCallback<Uri[]> webFileCallback;
    private String screen = "home";

    private Uri filesTreeUri;
    private String filesRootId;
    private String currentFolderId;
    private final ArrayDeque<String> folderHistory = new ArrayDeque<>();

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        restoreFilesTree();
        showHome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if ("downloads".equals(screen)) {
            refreshDownloads();
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private Button button(String label) {
        Button view = new Button(this);
        view.setText(label);
        view.setAllCaps(false);
        view.setTextColor(Color.WHITE);
        view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BUTTON_COLOR));
        return view;
    }

    private void base(String title) {
        disposeWebView();
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.setBackgroundColor(BACKGROUND);
        root.setFitsSystemWindows(true);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(dp(16) + bars.left, dp(12) + bars.top,
                        dp(16) + bars.right, dp(12) + bars.bottom);
                return insets;
            });
        }
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text("PhoneOS  /  " + title, 20, Color.WHITE);
        heading.setTypeface(null, Typeface.BOLD);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(52), 1));
        if (!"home".equals(screen)) {
            Button home = button("⌂");
            home.setContentDescription("На главный экран");
            header.addView(home, new LinearLayout.LayoutParams(dp(54), dp(48)));
            home.setOnClickListener(v -> showHome());
        }
        root.addView(header);

        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        root.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void disposeWebView() {
        if (web != null) {
            web.stopLoading();
            if (web.getParent() instanceof ViewGroup) {
                ((ViewGroup) web.getParent()).removeView(web);
            }
            web.destroy();
            web = null;
        }
        address = null;
        browserStatus = null;
        browserProgress = null;
    }

    private void addAction(String label, Runnable action) {
        Button actionButton = button(label);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(56));
        params.setMargins(0, dp(6), 0, dp(6));
        page.addView(actionButton, params);
        actionButton.setOnClickListener(v -> action.run());
    }

    private void showHome() {
        screen = "home";
        base("Главный экран");
        TextView intro = text("Браузер, файлы и загрузки — в одном приложении.", 16, Color.LTGRAY);
        page.addView(intro, new LinearLayout.LayoutParams(-1, dp(56)));
        addAction("🌐  Браузер", this::showBrowser);
        addAction("📁  Файлы", this::showFiles);
        addAction("⬇️  Загрузки", this::showDownloads);
        TextView note = text("Файлы открываются только из выбранной тобой папки.", 13, Color.GRAY);
        page.addView(note, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void showBrowser() {
        screen = "browser";
        base("Браузер");

        LinearLayout addressRow = new LinearLayout(this);
        addressRow.setGravity(Gravity.CENTER_VERTICAL);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(Color.LTGRAY);
        address.setHint("Поиск или адрес сайта");
        address.setText("https://www.google.com");
        address.setPadding(dp(10), 0, dp(10), 0);
        address.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        addressRow.addView(address, new LinearLayout.LayoutParams(0, dp(52), 1));
        Button go = button("Перейти");
        addressRow.addView(go, new LinearLayout.LayoutParams(dp(98), dp(52)));
        page.addView(addressRow);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        Button back = button("‹");
        Button forward = button("›");
        Button reload = button("↻");
        Button home = button("⌂");
        Button downloads = button("⬇");
        Button[] controlsArray = {back, forward, reload, home, downloads};
        for (Button control : controlsArray) {
            controls.addView(control, new LinearLayout.LayoutParams(0, dp(44), 1));
        }
        page.addView(controls);

        browserProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        browserProgress.setMax(100);
        page.addView(browserProgress, new LinearLayout.LayoutParams(-1, dp(3)));
        browserStatus = text("Готово", 12, Color.LTGRAY);
        page.addView(browserStatus, new LinearLayout.LayoutParams(-1, dp(28)));

        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleBrowserUrl(request.getUrl().toString());
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleBrowserUrl(url);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                if (address != null) {
                    address.setText(url);
                }
                if (browserStatus != null) {
                    browserStatus.setText("Загрузка страницы…");
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (address != null) {
                    address.setText(url);
                }
                if (browserStatus != null) {
                    browserStatus.setText(view.getTitle() == null ? url : view.getTitle());
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int progress) {
                if (browserProgress != null) {
                    browserProgress.setProgress(progress);
                    browserProgress.setVisibility(progress >= 100 ? View.GONE : View.VISIBLE);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (webFileCallback != null) {
                    webFileCallback.onReceiveValue(null);
                }
                webFileCallback = callback;
                Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                picker.addCategory(Intent.CATEGORY_OPENABLE);
                picker.setType("*/*");
                picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(picker, REQUEST_WEB_FILE);
                    return true;
                } catch (ActivityNotFoundException e) {
                    webFileCallback = null;
                    callback.onReceiveValue(null);
                    showMessage("Не найден системный выбор файлов.");
                    return false;
                }
            }
        });
        web.setDownloadListener((url, userAgent, disposition, mimeType, length) ->
                enqueueDownload(url, userAgent, disposition, mimeType));
        page.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        go.setOnClickListener(v -> navigate());
        address.setOnEditorActionListener((view, actionId, event) -> {
            navigate();
            return true;
        });
        back.setOnClickListener(v -> {
            if (web != null && web.canGoBack()) {
                web.goBack();
            }
        });
        forward.setOnClickListener(v -> {
            if (web != null && web.canGoForward()) {
                web.goForward();
            }
        });
        reload.setOnClickListener(v -> {
            if (web != null) {
                web.reload();
            }
        });
        home.setOnClickListener(v -> loadUrl("https://www.google.com"));
        downloads.setOnClickListener(v -> showDownloads());
        loadUrl("https://www.google.com");
    }

    private boolean handleBrowserUrl(String url) {
        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme();
        if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
            return false;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            showMessage("Нет приложения для открытия этой ссылки.");
        }
        return true;
    }

    private void navigate() {
        if (address == null) {
            return;
        }
        String input = address.getText().toString().trim();
        if (input.isEmpty()) {
            return;
        }
        String url;
        if (input.matches("(?i)^https?://.*")) {
            url = input;
        } else if (input.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) {
            showMessage("Поддерживаются только HTTP и HTTPS адреса.");
            return;
        } else if (input.contains(".") && !input.contains(" ")) {
            url = "https://" + input;
        } else {
            url = "https://www.google.com/search?q=" + Uri.encode(input);
        }
        loadUrl(url);
        Object service = getSystemService(Context.INPUT_METHOD_SERVICE);
        if (service instanceof InputMethodManager) {
            ((InputMethodManager) service).hideSoftInputFromWindow(address.getWindowToken(), 0);
        }
    }

    private void loadUrl(String url) {
        if (web != null) {
            web.loadUrl(url);
        }
    }

    private void enqueueDownload(String url, String userAgent, String disposition, String mimeType) {
        try {
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) {
                showMessage("Менеджер загрузок Android недоступен.");
                return;
            }
            String filename = android.webkit.URLUtil.guessFileName(url, disposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(filename);
            request.setDescription("PhoneOS");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            if (mimeType != null && !mimeType.isEmpty()) {
                request.setMimeType(mimeType);
            }
            if (userAgent != null && !userAgent.isEmpty()) {
                request.addRequestHeader("User-Agent", userAgent);
            }
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null && !cookie.isEmpty()) {
                request.addRequestHeader("Cookie", cookie);
            }
            if (web != null && web.getUrl() != null) {
                request.addRequestHeader("Referer", web.getUrl());
            }
            manager.enqueue(request);
            showMessage("Загрузка началась. Статус появится в «Загрузках».");
        } catch (IllegalArgumentException | SecurityException e) {
            showMessage("Не удалось начать загрузку: " + e.getMessage());
        }
    }

    private void showFiles() {
        screen = "files";
        base("Файлы");
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button choose = button(filesTreeUri == null ? "Выбрать папку" : "Сменить папку");
        Button up = button("←");
        Button refresh = button("↻");
        Button newFolder = button("+ Папка");
        actions.addView(choose, new LinearLayout.LayoutParams(0, dp(48), 2));
        actions.addView(up, new LinearLayout.LayoutParams(0, dp(48), 1));
        actions.addView(refresh, new LinearLayout.LayoutParams(0, dp(48), 1));
        actions.addView(newFolder, new LinearLayout.LayoutParams(0, dp(48), 2));
        page.addView(actions);
        choose.setOnClickListener(v -> pickFilesTree());
        up.setOnClickListener(v -> goToParentFolder());
        refresh.setOnClickListener(v -> renderFiles());
        newFolder.setOnClickListener(v -> createFolder());

        Button pickFiles = button("Выбрать отдельные файлы");
        page.addView(pickFiles, new LinearLayout.LayoutParams(-1, dp(46)));
        pickFiles.setOnClickListener(v -> pickFiles());

        TextView location = text("", 13, Color.LTGRAY);
        page.addView(location, new LinearLayout.LayoutParams(-1, dp(36)));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        renderFiles(location, list);
    }

    private void pickFilesTree() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_PICK_TREE);
        } catch (ActivityNotFoundException e) {
            showMessage("Не найден системный выбор папки.");
        }
    }

    private void pickFiles() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(intent, REQUEST_PICK_FILES);
        } catch (ActivityNotFoundException e) {
            showMessage("Не найден системный выбор файлов.");
        }
    }

    private void renderFiles() {
        showFiles();
    }

    private void renderFiles(TextView location, LinearLayout list) {
        list.removeAllViews();
        if (filesTreeUri == null || filesRootId == null || currentFolderId == null) {
            location.setText("Выбери папку, чтобы просматривать и упорядочивать её содержимое.");
            TextView empty = text("PhoneOS не просматривает всё устройство без разрешения. "
                    + "Доступ даётся только к выбранной папке.", 15, Color.LTGRAY);
            list.addView(empty, new LinearLayout.LayoutParams(-1, dp(90)));
            return;
        }

        location.setText("Папка: " + documentName(currentFolderId));
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                filesTreeUri, currentFolderId);
        String[] columns = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
        };
        try (Cursor cursor = getContentResolver().query(childrenUri, columns, null, null, null)) {
            if (cursor == null) {
                throw new IllegalStateException("Провайдер файлов не вернул список.");
            }
            if (!cursor.moveToFirst()) {
                list.addView(text("Папка пуста.", 15, Color.LTGRAY),
                        new LinearLayout.LayoutParams(-1, dp(56)));
                return;
            }
            do {
                String id = cursor.getString(cursor.getColumnIndexOrThrow(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID));
                String name = cursor.getString(cursor.getColumnIndexOrThrow(
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME));
                String mime = cursor.getString(cursor.getColumnIndexOrThrow(
                        DocumentsContract.Document.COLUMN_MIME_TYPE));
                long size = cursor.getLong(cursor.getColumnIndexOrThrow(
                        DocumentsContract.Document.COLUMN_SIZE));
                addFileRow(list, id, name, mime, size);
            } while (cursor.moveToNext());
        } catch (Exception e) {
            list.addView(text("Не удалось прочитать папку: " + e.getMessage(),
                    14, Color.rgb(255, 170, 170)),
                    new LinearLayout.LayoutParams(-1, dp(80)));
        }
    }

    private void addFileRow(LinearLayout list, String id, String name, String mime, long size) {
        boolean directory = DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView item = text((directory ? "📁  " : "📄  ") + name
                + (directory ? "" : "  ·  " + readableSize(size)), 14, Color.WHITE);
        item.setMaxLines(2);
        item.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(item, new LinearLayout.LayoutParams(0, dp(58), 1));
        Button menu = button("⋮");
        row.addView(menu, new LinearLayout.LayoutParams(dp(52), dp(48)));
        list.addView(row, new LinearLayout.LayoutParams(-1, dp(62)));
        item.setOnClickListener(v -> {
            if (directory) {
                folderHistory.push(currentFolderId);
                currentFolderId = id;
                showFiles();
            } else {
                openDocument(id, mime);
            }
        });
        menu.setOnClickListener(v -> showFileMenu(menu, id, name, mime, directory));
    }

    private void showFileMenu(View anchor, String id, String name, String mime, boolean directory) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (directory) {
            menu.getMenu().add("Открыть");
        } else {
            menu.getMenu().add("Открыть");
            menu.getMenu().add("Поделиться");
        }
        menu.getMenu().add("Переименовать");
        menu.getMenu().add("Удалить");
        menu.setOnMenuItemClickListener(item -> {
            String action = item.getTitle().toString();
            if ("Открыть".equals(action)) {
                if (directory) {
                    folderHistory.push(currentFolderId);
                    currentFolderId = id;
                    showFiles();
                } else {
                    openDocument(id, mime);
                }
            } else if ("Поделиться".equals(action)) {
                shareDocument(id, mime);
            } else if ("Переименовать".equals(action)) {
                renameDocument(id, name);
            } else if ("Удалить".equals(action)) {
                confirmDeleteDocument(id, name);
            }
            return true;
        });
        menu.show();
    }

    private void openDocument(String documentId, String mimeType) {
        Uri uri = DocumentsContract.buildDocumentUriUsingTree(filesTreeUri, documentId);
        openUri(uri, mimeType);
    }

    private void shareDocument(String documentId, String mimeType) {
        Uri uri = DocumentsContract.buildDocumentUriUsingTree(filesTreeUri, documentId);
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType(mimeType == null || mimeType.isEmpty() ? "*/*" : mimeType);
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(share, "Поделиться файлом"));
        } catch (ActivityNotFoundException e) {
            showMessage("Нет приложения для отправки файла.");
        }
    }

    private void renameDocument(String documentId, String oldName) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(oldName);
        new AlertDialog.Builder(this)
                .setTitle("Переименовать")
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String newName = input.getText().toString().trim();
                    if (newName.isEmpty()) {
                        showMessage("Имя не может быть пустым.");
                        return;
                    }
                    try {
                        DocumentsContract.renameDocument(getContentResolver(),
                                DocumentsContract.buildDocumentUriUsingTree(
                                        filesTreeUri, documentId), newName);
                        showFiles();
                    } catch (Exception e) {
                        showMessage("Не удалось переименовать файл: " + e.getMessage());
                    }
                })
                .show();
    }

    private void confirmDeleteDocument(String documentId, String name) {
        new AlertDialog.Builder(this)
                .setTitle("Удалить?")
                .setMessage("«" + name + "» будет удалён из выбранной папки.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) -> {
                    try {
                        DocumentsContract.deleteDocument(getContentResolver(),
                                DocumentsContract.buildDocumentUriUsingTree(
                                        filesTreeUri, documentId));
                        showFiles();
                    } catch (Exception e) {
                        showMessage("Не удалось удалить файл: " + e.getMessage());
                    }
                })
                .show();
    }

    private void createFolder() {
        if (filesTreeUri == null || currentFolderId == null) {
            showMessage("Сначала выбери папку.");
            return;
        }
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Имя папки");
        new AlertDialog.Builder(this)
                .setTitle("Новая папка")
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Создать", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        showMessage("Имя не может быть пустым.");
                        return;
                    }
                    try {
                        Uri parent = DocumentsContract.buildDocumentUriUsingTree(
                                filesTreeUri, currentFolderId);
                        DocumentsContract.createDocument(getContentResolver(), parent,
                                DocumentsContract.Document.MIME_TYPE_DIR, name);
                        showFiles();
                    } catch (Exception e) {
                        showMessage("Не удалось создать папку: " + e.getMessage());
                    }
                })
                .show();
    }

    private void goToParentFolder() {
        if (!folderHistory.isEmpty()) {
            currentFolderId = folderHistory.pop();
            showFiles();
        } else {
            showMessage("Ты уже в выбранной папке.");
        }
    }

    private void restoreFilesTree() {
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        String saved = preferences.getString(TREE_URI_KEY, null);
        if (saved == null) {
            return;
        }
        try {
            filesTreeUri = Uri.parse(saved);
            filesRootId = DocumentsContract.getTreeDocumentId(filesTreeUri);
            currentFolderId = filesRootId;
        } catch (Exception e) {
            filesTreeUri = null;
            filesRootId = null;
            currentFolderId = null;
            preferences.edit().remove(TREE_URI_KEY).apply();
        }
    }

    private void acceptFilesTree(Intent data) {
        Uri uri = data.getData();
        if (uri == null) {
            showMessage("Папка не выбрана.");
            return;
        }
        int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            getContentResolver().takePersistableUriPermission(uri, flags);
            filesTreeUri = uri;
            filesRootId = DocumentsContract.getTreeDocumentId(uri);
            currentFolderId = filesRootId;
            folderHistory.clear();
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString(TREE_URI_KEY, uri.toString()).apply();
            showFiles();
        } catch (Exception e) {
            showMessage("Не удалось сохранить доступ к папке: " + e.getMessage());
        }
    }

    private String documentName(String documentId) {
        Uri uri = DocumentsContract.buildDocumentUriUsingTree(filesTreeUri, documentId);
        String[] columns = {DocumentsContract.Document.COLUMN_DISPLAY_NAME};
        try (Cursor cursor = getContentResolver().query(uri, columns, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception e) {
            return "выбранное расположение";
        }
        return "выбранное расположение";
    }

    private void showPickedFiles(List<Uri> uris) {
        screen = "picked";
        base("Выбранные файлы");
        if (uris.isEmpty()) {
            page.addView(text("Файлы не выбраны.", 15, Color.LTGRAY));
            return;
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        for (Uri uri : uris) {
            String name = displayName(uri);
            Button item = button("📄  " + name);
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            list.addView(item, new LinearLayout.LayoutParams(-1, dp(54)));
            item.setOnClickListener(v -> openUri(uri, getContentResolver().getType(uri)));
        }
        addAction("← К файлам", this::showFiles);
    }

    private String displayName(Uri uri) {
        String name = uri.getLastPathSegment();
        String[] columns = {OpenableColumns.DISPLAY_NAME};
        try (Cursor cursor = getContentResolver().query(uri, columns, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    name = cursor.getString(index);
                }
            }
        } catch (Exception e) {
            showMessage("Не удалось прочитать имя файла: " + e.getMessage());
        }
        return name == null ? "Файл" : name;
    }

    private void openUri(Uri uri, String mimeType) {
        String type = mimeType;
        if (type == null || type.isEmpty() || "*/*".equals(type)) {
            type = getContentResolver().getType(uri);
        }
        Intent open = new Intent(Intent.ACTION_VIEW);
        open.setDataAndType(uri, type == null || type.isEmpty() ? "*/*" : type);
        open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(open);
        } catch (ActivityNotFoundException e) {
            showMessage("Нет приложения, которое может открыть этот файл.");
        } catch (SecurityException e) {
            showMessage("Нет разрешения на чтение этого файла.");
        }
    }

    private void showDownloads() {
        screen = "downloads";
        base("Загрузки");
        Button refresh = button("Обновить список");
        page.addView(refresh, new LinearLayout.LayoutParams(-1, dp(48)));
        refresh.setOnClickListener(v -> refreshDownloads());
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        refreshDownloads(list);
    }

    private void refreshDownloads() {
        if (!"downloads".equals(screen) || page == null) {
            return;
        }
        if (page.getChildCount() < 2) {
            return;
        }
        View child = page.getChildAt(1);
        if (child instanceof ScrollView) {
            View list = ((ScrollView) child).getChildAt(0);
            if (list instanceof LinearLayout) {
                refreshDownloads((LinearLayout) list);
            }
        }
    }

    private void refreshDownloads(LinearLayout list) {
        list.removeAllViews();
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager == null) {
            list.addView(text("Менеджер загрузок Android недоступен.", 15, Color.LTGRAY));
            return;
        }
        try (Cursor cursor = manager.query(new DownloadManager.Query())) {
            if (cursor == null || !cursor.moveToFirst()) {
                list.addView(text("Здесь появятся файлы, загруженные в браузере PhoneOS.",
                        15, Color.LTGRAY), new LinearLayout.LayoutParams(-1, dp(76)));
                return;
            }
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                String title = cursor.getString(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                int status = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                int reason = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                long total = cursor.getLong(cursor.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                long downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                addDownloadRow(list, manager, id, title, status, reason, total, downloaded);
            } while (cursor.moveToNext());
        } catch (Exception e) {
            list.addView(text("Не удалось прочитать загрузки: " + e.getMessage(),
                    14, Color.rgb(255, 170, 170)),
                    new LinearLayout.LayoutParams(-1, dp(76)));
        }
    }

    private void addDownloadRow(LinearLayout list, DownloadManager manager, long id, String title,
                                int status, int reason, long total, long downloaded) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        String state = downloadStatus(status, reason);
        row.addView(text(title == null ? "Файл" : title, 15, Color.WHITE),
                new LinearLayout.LayoutParams(-1, dp(30)));
        String progress = total > 0
                ? "  ·  " + readableSize(downloaded) + " / " + readableSize(total) : "";
        row.addView(text(state + progress, 13, Color.LTGRAY),
                new LinearLayout.LayoutParams(-1, dp(26)));
        LinearLayout actions = new LinearLayout(this);
        if (status == DownloadManager.STATUS_SUCCESSFUL) {
            Button open = button("Открыть");
            actions.addView(open, new LinearLayout.LayoutParams(0, dp(42), 1));
            open.setOnClickListener(v -> {
                Uri uri = manager.getUriForDownloadedFile(id);
                if (uri != null) {
                    openUri(uri, manager.getMimeTypeForDownloadedFile(id));
                } else {
                    showMessage("Файл загрузки не найден.");
                }
            });
        } else if (status == DownloadManager.STATUS_RUNNING
                || status == DownloadManager.STATUS_PENDING
                || status == DownloadManager.STATUS_PAUSED) {
            Button cancel = button("Отменить");
            actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(42), 1));
            cancel.setOnClickListener(v -> {
                manager.remove(id);
                refreshDownloads();
            });
        }
        Button remove = button("Удалить");
        actions.addView(remove, new LinearLayout.LayoutParams(0, dp(42), 1));
        remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Удалить загрузку?")
                .setMessage("Запись и загруженный файл будут удалены.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) -> {
                    manager.remove(id);
                    refreshDownloads();
                })
                .show());
        row.addView(actions);
        list.addView(row, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private String downloadStatus(int status, int reason) {
        if (status == DownloadManager.STATUS_PENDING) return "В очереди";
        if (status == DownloadManager.STATUS_RUNNING) return "Загружается";
        if (status == DownloadManager.STATUS_PAUSED) return "Приостановлено";
        if (status == DownloadManager.STATUS_SUCCESSFUL) return "Готово";
        if (status == DownloadManager.STATUS_FAILED) return "Ошибка (код " + reason + ")";
        return "Неизвестный статус";
    }

    private String readableSize(long bytes) {
        if (bytes < 0) {
            return "размер неизвестен";
        }
        if (bytes < 1024) {
            return bytes + " Б";
        }
        if (bytes < 1024 * 1024) {
            return String.format(java.util.Locale.getDefault(), "%.1f КБ", bytes / 1024.0);
        }
        return String.format(java.util.Locale.getDefault(), "%.1f МБ",
                bytes / (1024.0 * 1024.0));
    }

    private ArrayList<Uri> selectedUris(Intent data) {
        ArrayList<Uri> uris = new ArrayList<>();
        ClipData clips = data.getClipData();
        if (clips != null) {
            for (int i = 0; i < clips.getItemCount(); i++) {
                Uri uri = clips.getItemAt(i).getUri();
                if (uri != null) {
                    uris.add(uri);
                }
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        return uris;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_WEB_FILE) {
            if (webFileCallback != null) {
                webFileCallback.onReceiveValue(resultCode == RESULT_OK && data != null
                        ? selectedUris(data).toArray(new Uri[0]) : null);
                webFileCallback = null;
            }
            return;
        }
        if (requestCode == REQUEST_PICK_TREE && resultCode == RESULT_OK && data != null) {
            acceptFilesTree(data);
        } else if (requestCode == REQUEST_PICK_FILES && resultCode == RESULT_OK && data != null) {
            showPickedFiles(selectedUris(data));
        }
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onBackPressed() {
        if ("browser".equals(screen) && web != null && web.canGoBack()) {
            web.goBack();
        } else if ("files".equals(screen) && !folderHistory.isEmpty()) {
            goToParentFolder();
        } else {
            showHome();
        }
    }

    @Override
    protected void onDestroy() {
        if (webFileCallback != null) {
            webFileCallback.onReceiveValue(null);
            webFileCallback = null;
        }
        disposeWebView();
        super.onDestroy();
    }
}
