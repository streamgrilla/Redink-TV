package tv.redink.rewind2026;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String APP_ASSET_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + APP_ASSET_HOST + "/assets/index.html";
    private static final String[] SUPPORTED_EXTENSIONS = {".mp4", ".m4v", ".webm", ".ogv", ".ogg"};
    private static final Pattern RANGE_PATTERN = Pattern.compile("^bytes=(\\d*)-(\\d*)$");

    private WebView webView;
    private WebViewAssetLoader assetLoader;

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
        ensureBundledVideos();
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
            String requestPath = request.getUrl().getEncodedPath();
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

    private void copyBundledFiles(String assetPath, File destination) throws IOException {
        String[] children = getAssets().list(assetPath);
        if (children != null && children.length > 0) {
            if (!destination.exists() && !destination.mkdirs()) {
                throw new IOException("No se pudo crear " + destination);
            }
            for (String child : children) {
                copyBundledFiles(assetPath + "/" + child, new File(destination, child));
            }
            return;
        }

        if (!isSupportedVideo(destination)) return;
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("No se pudo crear " + parent);
        }
        try (InputStream input = getAssets().open(assetPath);
             OutputStream output = new java.io.FileOutputStream(destination)) {
            byte[] buffer = new byte[256 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
        }
    }

    private synchronized void ensureBundledVideos() {
        File directory = videoDirectory();
        File marker = new File(directory, ".bundled-" + BuildConfig.VERSION_CODE);
        if (marker.isFile()) return;

        try {
            if (!directory.exists() && !directory.mkdirs()) {
                throw new IOException("No se pudo crear el directorio de videos.");
            }
            String[] packaged = getAssets().list("videos");
            if (packaged != null) {
                for (String item : packaged) {
                    copyBundledFiles("videos/" + item, new File(directory, item));
                }
            }
            if (!marker.createNewFile() && !marker.isFile()) {
                throw new IOException("No se pudo guardar la marca de biblioteca.");
            }
        } catch (IOException error) {
            android.util.Log.e("RedinkTV", "No se pudieron preparar los videos incluidos", error);
        }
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
    }

    @Override
    public void onBackPressed() {
        if (webView == null) {
            super.onBackPressed();
            return;
        }
        webView.evaluateJavascript(
                "document.getElementById('remotePanel')?.classList.contains('open') ? 'open' : 'closed';",
                state -> {
                    if (webView == null) return;
                    if ("\"open\"".equals(state)) {
                        webView.evaluateJavascript("document.getElementById('closeRemote')?.click();", null);
                    } else {
                        finish();
                    }
                }
        );
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("RedinkAndroid");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
