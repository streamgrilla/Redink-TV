package tv.redink.rewind2026;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int PICK_VIDEOS_REQUEST = 7301;
    private static final String APP_ASSET_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + APP_ASSET_HOST + "/assets/index.html";
    private static final String[] SUPPORTED_EXTENSIONS = {".mp4", ".m4v", ".webm", ".ogv", ".ogg"};
    private static final Pattern RANGE_PATTERN = Pattern.compile("^bytes=(\\d*)-(\\d*)$");

    private WebView webView;
    private WebViewAssetLoader assetLoader;
    private final ExecutorService fileExecutor = Executors.newSingleThreadExecutor();
    private boolean pickerOpen = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().setBackgroundDrawableResource(android.R.color.black);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();

        assetLoader = new WebViewAssetLoader.Builder()
                .setDomain(APP_ASSET_HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        webView.getSettings().setSupportZoom(false);
        webView.getSettings().setBuiltInZoomControls(false);
        webView.getSettings().setDisplayZoomControls(false);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webView.getSettings().setSafeBrowsingEnabled(true);
        }

        webView.addJavascriptInterface(new RedinkAndroidBridge(), "RedinkAndroid");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (APP_ASSET_HOST.equals(uri.getHost()) && uri.getPath() != null
                        && uri.getPath().startsWith("/videos/")) {
                    return serveLocalVideo(request);
                }
                return assetLoader.shouldInterceptRequest(uri);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (APP_ASSET_HOST.equals(uri.getHost())) return false;
                if ("https".equalsIgnoreCase(uri.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {
                        showToast("No se pudo abrir el enlace.");
                    }
                }
                return true;
            }
        });

        setContentView(webView);
        webView.loadUrl(APP_URL);
    }

    private void hideSystemBars() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                );
            }
        } else {
            window.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private File videoDirectory() {
        File base = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (base == null) base = getFilesDir();
        File directory = new File(base, "RedinkTV/videos");
        if (!directory.exists() && !directory.mkdirs()) {
            return new File(getFilesDir(), "videos");
        }
        return directory;
    }

    private boolean isSupportedVideo(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        for (String extension : SUPPORTED_EXTENSIONS) {
            if (name.endsWith(extension)) return true;
        }
        return false;
    }

    private void collectVideos(File directory, List<File> output) {
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) collectVideos(child, output);
            else if (child.isFile() && isSupportedVideo(child)) output.add(child);
        }
    }

    private JSONArray playlist() {
        JSONArray result = new JSONArray();
        File root = videoDirectory();
        List<File> videos = new ArrayList<>();
        collectVideos(root, videos);
        Collections.sort(videos, Comparator.comparing(
                file -> file.getName().toLowerCase(Locale.ROOT)
        ));
        String rootPath = root.getAbsolutePath() + File.separator;
        for (File file : videos) {
            try {
                String relative = file.getCanonicalPath().substring(root.getCanonicalPath().length() + 1)
                        .replace(File.separatorChar, '/');
                JSONObject item = new JSONObject();
                item.put("title", file.getName());
                item.put("file", "https://" + APP_ASSET_HOST + "/videos/" + Uri.encode(relative, "/"));
                result.put(item);
            } catch (Exception ignored) {
                // Ignore an unreadable path rather than breaking the full playlist.
            }
        }
        return result;
    }

    private WebResourceResponse plainResponse(int status, String reason, String message) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "text/plain; charset=utf-8");
        headers.put("Content-Length", String.valueOf(message.getBytes().length));
        headers.put("Cache-Control", "no-store");
        return new WebResourceResponse(
                "text/plain", "UTF-8", status, reason, headers,
                new ByteArrayInputStream(message.getBytes())
        );
    }

    private WebResourceResponse serveLocalVideo(WebResourceRequest request) {
        try {
            String requestPath = request.getUrl().getPath();
            String encodedRelative = requestPath.substring("/videos/".length());
            String relative = Uri.decode(encodedRelative);
            if (relative.isEmpty() || relative.startsWith("/") || relative.contains("\\")
                    || relative.equals("..") || relative.startsWith("../")
                    || relative.contains("/../")) {
                return plainResponse(403, "Forbidden", "Forbidden");
            }

            File root = videoDirectory().getCanonicalFile();
            File target = new File(root, relative).getCanonicalFile();
            String rootPrefix = root.getPath() + File.separator;
            if (!target.getPath().startsWith(rootPrefix)) {
                return plainResponse(403, "Forbidden", "Forbidden");
            }
            if (!target.isFile()) return plainResponse(404, "Not Found", "Video not found");

            long total = target.length();
            long start = 0;
            long end = Math.max(0, total - 1);
            int status = 200;
            String range = null;
            for (Map.Entry<String, String> entry : request.getRequestHeaders().entrySet()) {
                if ("range".equalsIgnoreCase(entry.getKey())) {
                    range = entry.getValue();
                    break;
                }
            }

            if (range != null) {
                Matcher matcher = RANGE_PATTERN.matcher(range.trim());
                if (!matcher.matches() || total == 0) {
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Content-Range", "bytes */" + total);
                    headers.put("Content-Length", "0");
                    headers.put("Accept-Ranges", "bytes");
                    return new WebResourceResponse(
                            "text/plain", "UTF-8", 416, "Range Not Satisfiable",
                            headers, new ByteArrayInputStream(new byte[0])
                    );
                }

                String first = matcher.group(1);
                String last = matcher.group(2);
                if (first.isEmpty()) {
                    long suffix = last.isEmpty() ? 0 : Long.parseLong(last);
                    if (suffix <= 0) return plainResponse(416, "Range Not Satisfiable", "");
                    start = Math.max(0, total - suffix);
                    end = total - 1;
                } else {
                    start = Long.parseLong(first);
                    end = last.isEmpty() ? total - 1 : Long.parseLong(last);
                    if (start >= total || end < start) {
                        Map<String, String> headers = new HashMap<>();
                        headers.put("Content-Range", "bytes */" + total);
                        headers.put("Content-Length", "0");
                        headers.put("Accept-Ranges", "bytes");
                        return new WebResourceResponse(
                                "text/plain", "UTF-8", 416, "Range Not Satisfiable",
                                headers, new ByteArrayInputStream(new byte[0])
                        );
                    }
                    end = Math.min(end, total - 1);
                }
                status = 206;
            }

            long responseLength = total == 0 ? 0 : end - start + 1;
            String mime = mimeType(target);
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", mime);
            headers.put("Content-Length", String.valueOf(responseLength));
            headers.put("Accept-Ranges", "bytes");
            headers.put("Cache-Control", "no-store");
            if (status == 206) headers.put("Content-Range", "bytes " + start + "-" + end + "/" + total);

            FileInputStream input = new FileInputStream(target);
            input.getChannel().position(start);
            return new WebResourceResponse(
                    mime, null, status, status == 206 ? "Partial Content" : "OK", headers, input
            );
        } catch (Exception error) {
            return plainResponse(500, "Internal Server Error", "Unable to read video");
        }
    }

    private String mimeType(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp4") || name.endsWith(".m4v")) return "video/mp4";
        if (name.endsWith(".webm")) return "video/webm";
        if (name.endsWith(".ogv") || name.endsWith(".ogg")) return "video/ogg";
        return "application/octet-stream";
    }

    private String displayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) return cursor.getString(column);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        String fallback = uri.getLastPathSegment();
        return fallback == null ? "video" : fallback;
    }

    private File uniqueDestination(File directory, String originalName) {
        String cleanName = new File(originalName).getName()
                .replace("/", "_").replace("\\", "_").trim();
        if (cleanName.isEmpty() || cleanName.startsWith(".")) cleanName = "video.mp4";
        File candidate = new File(directory, cleanName);
        if (!candidate.exists()) return candidate;

        int dot = cleanName.lastIndexOf('.');
        String base = dot > 0 ? cleanName.substring(0, dot) : cleanName;
        String extension = dot > 0 ? cleanName.substring(dot) : "";
        int counter = 2;
        do {
            candidate = new File(directory, base + " (" + counter + ")" + extension);
            counter++;
        } while (candidate.exists());
        return candidate;
    }

    private int copySelectedVideos(List<Uri> uris) {
        File directory = videoDirectory();
        if (!directory.exists() && !directory.mkdirs()) return 0;
        int imported = 0;
        for (Uri uri : uris) {
            String name = displayName(uri);
            File extensionCheck = new File(name);
            if (!isSupportedVideo(extensionCheck)) continue;
            File destination = uniqueDestination(directory, name);
            try (InputStream input = getContentResolver().openInputStream(uri);
                 OutputStream output = new java.io.FileOutputStream(destination)) {
                if (input == null) continue;
                byte[] buffer = new byte[256 * 1024];
                int read;
                while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                imported++;
            } catch (Exception error) {
                if (destination.exists()) destination.delete();
            }
        }
        return imported;
    }

    private void openVideoPicker() {
        if (pickerOpen) return;
        pickerOpen = true;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "video/mp4", "video/x-m4v", "video/webm", "video/ogg", "application/ogg"
        });
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(intent, PICK_VIDEOS_REQUEST);
        } catch (Exception error) {
            pickerOpen = false;
            showToast("No se pudo abrir el selector de videos.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_VIDEOS_REQUEST) return;
        pickerOpen = false;
        if (resultCode != RESULT_OK || data == null) return;

        List<Uri> selected = new ArrayList<>();
        ClipData clipData = data.getClipData();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) {
                selected.add(clipData.getItemAt(i).getUri());
            }
        } else if (data.getData() != null) {
            selected.add(data.getData());
        }
        if (selected.isEmpty()) return;

        showToast("Importando " + selected.size() + " video(s)...");
        fileExecutor.execute(() -> {
            int imported = copySelectedVideos(selected);
            runOnUiThread(() -> {
                showToast(imported > 0
                        ? "Videos importados: " + imported
                        : "No se importaron videos compatibles. Usá MP4, M4V, WebM, OGV u OGG.");
                if (webView != null) {
                    webView.evaluateJavascript(
                            "if (window.redinkReloadPlaylist) window.redinkReloadPlaylist();", null
                    );
                }
            });
        });
    }

    private void showToast(String message) {
        runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show());
    }

    private final class RedinkAndroidBridge {
        @JavascriptInterface
        public boolean isAndroidApp() {
            return true;
        }

        @JavascriptInterface
        public String getPlaylist() {
            return playlist().toString();
        }

        @JavascriptInterface
        public void pickVideos() {
            runOnUiThread(MainActivity.this::openVideoPicker);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript(
                    "document.getElementById('closeRemote')?.click();", value -> {
                        if (webView != null) {
                            webView.evaluateJavascript(
                                    "document.getElementById('remotePanel')?.classList.contains('open') ? 'open' : 'closed';",
                                    state -> {
                                        if ("'closed'".equals(state)) finish();
                                        else webView.evaluateJavascript(
                                                "document.getElementById('closeRemote')?.click();", null
                                        );
                                    }
                            );
                        }
                    }
            );
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("RedinkAndroid");
            webView.destroy();
            webView = null;
        }
        fileExecutor.shutdown();
        super.onDestroy();
    }
}
