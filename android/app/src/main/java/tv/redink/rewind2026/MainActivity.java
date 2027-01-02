package tv.redink.rewind2026;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.util.Log;
import android.view.Gravity;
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
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.webkit.WebViewAssetLoader;

import com.github.junrar.Junrar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class MainActivity extends Activity {
    private static final String APP_ASSET_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + APP_ASSET_HOST + "/assets/index.html";
    private static final String RELEASE_API =
            "https://api.github.com/repos/streamgrilla/Redink-TV/releases/tags/neave-videos-2027-01";
    private static final String RELEASE_TAG = "neave-videos-2027-01";
    private static final String LIBRARY_MARKER = "library-ready-" + RELEASE_TAG + ".json";
    private static final String[] SUPPORTED_EXTENSIONS = {".mp4", ".m4v", ".webm", ".ogv", ".ogg"};
    private static final Pattern VOLUME_PATTERN =
            Pattern.compile("^datafiles\\.part(\\d{3})\\.rar$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RANGE_PATTERN = Pattern.compile("^bytes=(\\d*)-(\\d*)$");
    private static final long STORAGE_SAFETY_BUFFER = 768L * 1024L * 1024L;
    private static final int DOWNLOAD_WORKERS = 3;
    private static final int IO_BUFFER_SIZE = 256 * 1024;

    private WebView webView;
    private WebViewAssetLoader assetLoader;
    private FrameLayout rootLayout;
    private View libraryOverlay;
    private TextView libraryStatus;
    private TextView libraryDetail;
    private ProgressBar libraryProgress;
    private Button retryButton;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bootstrapExecutor = Executors.newSingleThreadExecutor();
    private final AtomicLong downloadedBytes = new AtomicLong(0L);
    private final AtomicInteger completedVolumes = new AtomicInteger(0);
    private volatile long totalArchiveBytes = 0L;
    private volatile int totalVolumeCount = 0;
    private volatile String bootstrapStage = "Preparando la biblioteca...";
    private volatile boolean bootstrapRunning = false;
    private volatile boolean libraryReady = false;

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            renderLibraryProgress();
            if (bootstrapRunning) mainHandler.postDelayed(this, 500L);
        }
    };

    private static final class ReleaseAsset {
        final int partNumber;
        final String name;
        final String downloadUrl;
        final String sha256;
        final long size;

        ReleaseAsset(int partNumber, String name, String downloadUrl, String sha256, long size) {
            this.partNumber = partNumber;
            this.name = name;
            this.downloadUrl = downloadUrl;
            this.sha256 = sha256;
            this.size = size;
        }
    }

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
                        startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {
                        Log.w("RedinkTV", "No se pudo abrir el enlace externo.");
                    }
                }
                return true;
            }
        });

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);
        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        createLibraryOverlay();
        setContentView(rootLayout);

        int bundledVideos = countPackagedVideos();
        if (bundledVideos > 0) {
            libraryReady = true;
            libraryOverlay.setVisibility(View.GONE);
            Log.i("RedinkTV", "Biblioteca incluida en el APK: " + bundledVideos + " video(s).");
            webView.loadUrl(APP_URL);
        } else {
            showLibraryOverlay();
            libraryStatus.setText("No se encontró la biblioteca incluida.");
            libraryDetail.setText(
                    "Este APK no contiene assets/videos. Volvé a descargar la compilación completa."
            );
            retryButton.setVisibility(View.GONE);
        }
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

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void createLibraryOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.argb(246, 7, 5, 8));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(28), dp(26), dp(28), dp(24));
        panel.setBackgroundColor(Color.rgb(28, 8, 14));

        TextView heading = new TextView(this);
        heading.setText("REDINK TV");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(23);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        panel.addView(heading, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        TextView subtitle = new TextView(this);
        subtitle.setText("REDINK REWIND 2026");
        subtitle.setTextColor(Color.rgb(255, 83, 111));
        subtitle.setTextSize(12);
        subtitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subtitleParams.topMargin = dp(5);
        panel.addView(subtitle, subtitleParams);

        libraryStatus = new TextView(this);
        libraryStatus.setTextColor(Color.WHITE);
        libraryStatus.setTextSize(15);
        libraryStatus.setGravity(Gravity.CENTER);
        libraryStatus.setText("Preparando tu biblioteca de videos...");
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        statusParams.topMargin = dp(25);
        panel.addView(libraryStatus, statusParams);

        libraryProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        libraryProgress.setMax(1000);
        libraryProgress.setProgress(0);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(10)
        );
        progressParams.topMargin = dp(15);
        panel.addView(libraryProgress, progressParams);

        libraryDetail = new TextView(this);
        libraryDetail.setTextColor(Color.rgb(222, 187, 196));
        libraryDetail.setTextSize(11);
        libraryDetail.setGravity(Gravity.CENTER);
        libraryDetail.setText(
                "La biblioteca optimizada está incluida en el APK. " +
                "No se descarga ningún paquete adicional y podrás reproducir los videos sin conexión."
        );
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        detailParams.topMargin = dp(14);
        panel.addView(libraryDetail, detailParams);

        retryButton = new Button(this);
        retryButton.setText("REINTENTAR");
        retryButton.setTextColor(Color.WHITE);
        retryButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.rgb(190, 16, 48))
        );
        retryButton.setVisibility(View.GONE);
        retryButton.setOnClickListener(view -> startLibraryBootstrap());
        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        retryParams.topMargin = dp(16);
        panel.addView(retryButton, retryParams);

        int panelWidth = Math.min(dp(540), getResources().getDisplayMetrics().widthPixels - dp(32));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                Math.max(dp(280), panelWidth),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        overlay.addView(panel, panelParams);
        overlay.setVisibility(View.GONE);
        libraryOverlay = overlay;
        rootLayout.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
    }

    private void showLibraryOverlay() {
        if (libraryOverlay != null) libraryOverlay.setVisibility(View.VISIBLE);
        if (retryButton != null) retryButton.setVisibility(View.GONE);
    }

    private File appDataRoot() {
        File base = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (base == null) base = getFilesDir();
        File root = new File(base, "RedinkTV");
        if (!root.exists() && !root.mkdirs()) {
            root = new File(getFilesDir(), "RedinkTV");
            if (!root.exists()) root.mkdirs();
        }
        return root;
    }

    private File videoDirectory() {
        File directory = new File(appDataRoot(), "videos");
        if (!directory.exists()) directory.mkdirs();
        return directory;
    }

    private File archiveCacheDirectory() {
        File directory = new File(appDataRoot(), "download-cache");
        if (!directory.exists()) directory.mkdirs();
        return directory;
    }

    private File extractionDirectory() {
        return new File(appDataRoot(), "extracting");
    }

    private File markerFile() {
        return new File(appDataRoot(), LIBRARY_MARKER);
    }

    private boolean isSupportedVideo(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        for (String extension : SUPPORTED_EXTENSIONS) {
            if (name.endsWith(extension)) return true;
        }
        return false;
    }

    private boolean isSupportedPackagedVideo(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : SUPPORTED_EXTENSIONS) {
            if (lower.endsWith(extension)) return true;
        }
        return false;
    }

    private void collectPackagedVideos(String directory, List<String> output) throws IOException {
        String[] children = getAssets().list(directory);
        if (children == null) return;
        for (String child : children) {
            String assetPath = directory + "/" + child;
            String[] nested = getAssets().list(assetPath);
            if (nested != null && nested.length > 0) {
                collectPackagedVideos(assetPath, output);
            } else if (isSupportedPackagedVideo(child)) {
                output.add(assetPath);
            }
        }
    }

    private List<String> packagedVideoPaths() throws IOException {
        List<String> result = new ArrayList<>();
        collectPackagedVideos("videos", result);
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    private int countPackagedVideos() {
        try {
            return packagedVideoPaths().size();
        } catch (IOException error) {
            Log.e("RedinkTV", "No se pudo leer la biblioteca incluida en el APK.", error);
            return 0;
        }
    }

    private void collectVideos(File directory, List<File> output) {
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) collectVideos(child, output);
            else if (child.isFile() && isSupportedVideo(child)) output.add(child);
        }
    }

    private int countVideos(File directory) {
        List<File> files = new ArrayList<>();
        collectVideos(directory, files);
        return files.size();
    }

    private boolean isLibraryReady() {
        return markerFile().isFile() && countVideos(videoDirectory()) > 0;
    }

    private JSONArray playlist() {
        JSONArray result = new JSONArray();
        try {
            for (String assetPath : packagedVideoPaths()) {
                String relative = assetPath.substring("videos/".length());
                JSONObject item = new JSONObject();
                item.put("title", new File(relative).getName());
                item.put("file", "https://" + APP_ASSET_HOST + "/videos/" + Uri.encode(relative, "/"));
                result.put(item);
            }
        } catch (Exception error) {
            Log.e("RedinkTV", "No se pudo generar la lista de reproducción.", error);
        }
        return result;
    }

    private void startLibraryBootstrap() {
        if (bootstrapRunning || libraryReady) return;
        bootstrapRunning = true;
        bootstrapStage = "Conectando con la biblioteca de Redink TV...";
        downloadedBytes.set(0L);
        completedVolumes.set(0);
        totalArchiveBytes = 0L;
        totalVolumeCount = 0;
        retryButton.setVisibility(View.GONE);
        libraryProgress.setIndeterminate(false);
        libraryProgress.setProgress(0);
        showLibraryOverlay();
        mainHandler.removeCallbacks(progressTicker);
        mainHandler.post(progressTicker);
        bootstrapExecutor.execute(() -> {
            try {
                bootstrapLibrary();
                libraryReady = true;
                bootstrapRunning = false;
                mainHandler.removeCallbacks(progressTicker);
                runOnUiThread(() -> {
                    libraryOverlay.setVisibility(View.GONE);
                    if (webView != null) webView.loadUrl(APP_URL);
                });
            } catch (Exception error) {
                Log.e("RedinkTV", "No se pudo preparar la biblioteca multimedia.", error);
                bootstrapRunning = false;
                bootstrapStage = "No se pudo preparar la biblioteca.";
                mainHandler.removeCallbacks(progressTicker);
                runOnUiThread(() -> {
                    libraryProgress.setIndeterminate(false);
                    libraryStatus.setText("No se pudo preparar la biblioteca.");
                    libraryDetail.setText(error.getMessage() == null
                            ? "Comprobá la conexión y el espacio disponible, y volvé a intentar."
                            : error.getMessage());
                    retryButton.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void renderLibraryProgress() {
        if (libraryStatus == null || libraryDetail == null || libraryProgress == null) return;
        libraryStatus.setText(bootstrapStage);

        if (totalArchiveBytes > 0L && bootstrapStage.startsWith("Descargando")) {
            long current = Math.min(downloadedBytes.get(), totalArchiveBytes);
            int percentage = (int) Math.min(1000L, (current * 1000L) / totalArchiveBytes);
            libraryProgress.setIndeterminate(false);
            libraryProgress.setProgress(percentage);
            libraryDetail.setText(
                    formatBytes(current) + " / " + formatBytes(totalArchiveBytes)
                            + " · " + completedVolumes.get() + " / " + totalVolumeCount + " volúmenes"
            );
        } else if (bootstrapStage.startsWith("Extrayendo") || bootstrapStage.startsWith("Preparando")) {
            libraryProgress.setIndeterminate(true);
        }
    }

    private String formatBytes(long bytes) {
        double gib = bytes / (1024d * 1024d * 1024d);
        if (gib >= 1d) return String.format(Locale.ROOT, "%.2f GB", gib);
        return String.format(Locale.ROOT, "%.0f MB", bytes / (1024d * 1024d));
    }

    private List<ReleaseAsset> fetchReleaseAssets() throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(RELEASE_API).openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", "Redink-TV-Android");
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(60000);

            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub respondió HTTP " + status + " al consultar la biblioteca.");
            }

            StringBuilder body = new StringBuilder();
            try (InputStream input = new BufferedInputStream(connection.getInputStream())) {
                byte[] buffer = new byte[IO_BUFFER_SIZE];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    body.append(new String(buffer, 0, count, StandardCharsets.UTF_8));
                }
            }

            JSONObject release = new JSONObject(body.toString());
            if (!RELEASE_TAG.equals(release.optString("tag_name"))) {
                throw new IOException("GitHub devolvió una versión de biblioteca inesperada.");
            }
            if (release.optBoolean("draft", true)) {
                throw new IOException("La biblioteca multimedia todavía no está publicada.");
            }

            JSONArray assetsJson = release.optJSONArray("assets");
            if (assetsJson == null) throw new IOException("La Release no contiene una lista de archivos.");

            Map<Integer, ReleaseAsset> ordered = new java.util.TreeMap<>();
            long sizeSum = 0L;
            for (int i = 0; i < assetsJson.length(); i++) {
                JSONObject item = assetsJson.getJSONObject(i);
                String name = item.optString("name", "");
                Matcher matcher = VOLUME_PATTERN.matcher(name);
                if (!matcher.matches() || !"uploaded".equals(item.optString("state"))) continue;

                int part = Integer.parseInt(matcher.group(1));
                long size = item.optLong("size", 0L);
                String url = item.optString("browser_download_url", "");
                String digest = item.optString("digest", "");
                if (size <= 0L || url.isEmpty() || !digest.matches("sha256:[0-9a-fA-F]{64}")) {
                    throw new IOException("El volumen " + name + " no tiene metadatos de integridad válidos.");
                }
                ordered.put(part, new ReleaseAsset(part, name, url, digest.substring("sha256:".length()).toLowerCase(Locale.ROOT), size));
                sizeSum += size;
            }

            if (ordered.isEmpty()) throw new IOException("No se encontraron volúmenes de video en GitHub.");
            List<ReleaseAsset> assets = new ArrayList<>(ordered.values());
            for (int i = 0; i < assets.size(); i++) {
                if (assets.get(i).partNumber != i + 1) {
                    throw new IOException("La biblioteca está incompleta: falta el volumen " + (i + 1) + ".");
                }
            }
            totalArchiveBytes = sizeSum;
            totalVolumeCount = assets.size();
            return assets;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String readSmallText(File file) {
        if (!file.isFile()) return "";
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[(int) Math.min(file.length(), 256)];
            int count = input.read(buffer);
            return count <= 0 ? "" : new String(buffer, 0, count, StandardCharsets.UTF_8).trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    private void writeSmallText(File file, String value) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("No se pudo crear la carpeta de descargas.");
        }
        try (OutputStream output = new BufferedOutputStream(new FileOutputStream(file))) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[IO_BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder hex = new StringBuilder();
        for (byte value : digest.digest()) hex.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        return hex.toString();
    }

    private boolean isVerifiedAsset(File destination, File marker, ReleaseAsset asset) {
        return destination.isFile()
                && destination.length() == asset.size
                && asset.sha256.equalsIgnoreCase(readSmallText(marker));
    }

    private long countVerifiedCacheBytes(List<ReleaseAsset> assets) {
        long total = 0L;
        File cache = archiveCacheDirectory();
        for (ReleaseAsset asset : assets) {
            File destination = new File(cache, asset.name);
            File verified = new File(cache, asset.name + ".verified");
            if (isVerifiedAsset(destination, verified, asset)) total += asset.size;
        }
        return total;
    }

    private void bootstrapLibrary() throws Exception {
        List<ReleaseAsset> assets = fetchReleaseAssets();
        File root = appDataRoot();
        StatFs stat = new StatFs(root.getAbsolutePath());
        long available = stat.getAvailableBytes();
        long alreadyVerified = countVerifiedCacheBytes(assets);
        long remainingDownload = Math.max(0L, totalArchiveBytes - alreadyVerified);
        long requiredFree = remainingDownload + totalArchiveBytes + STORAGE_SAFETY_BUFFER;
        if (available < requiredFree) {
            throw new IOException(
                    "Espacio insuficiente. La biblioteca ocupa " + formatBytes(totalArchiveBytes)
                            + " y necesitás aproximadamente " + formatBytes(requiredFree)
                            + " libres para descargarla y prepararla. Liberá espacio y tocá REINTENTAR."
            );
        }

        bootstrapStage = "Descargando la biblioteca (primera instalación)...";
        downloadAllVolumes(assets);

        bootstrapStage = "Extrayendo los videos. No cierres Redink TV...";
        File staging = extractionDirectory();
        deleteRecursively(staging);
        if (!staging.mkdirs() && !staging.isDirectory()) {
            throw new IOException("No se pudo crear la carpeta temporal de extracción.");
        }

        File firstVolume = new File(archiveCacheDirectory(), assets.get(0).name);
        List<File> extractedFiles = Junrar.extract(firstVolume, staging);
        if (extractedFiles == null || extractedFiles.isEmpty()) {
            throw new IOException("Junrar no encontró archivos extraíbles en la biblioteca. Los volúmenes se conservaron para reintentar.");
        }

        // The original 4.92 GB archive can be removed once the RAR extraction succeeded.
        deleteRecursively(archiveCacheDirectory());

        bootstrapStage = "Organizando la biblioteca de videos...";
        File videos = videoDirectory();
        deleteRecursively(videos);
        if (!videos.mkdirs() && !videos.isDirectory()) {
            throw new IOException("No se pudo crear la biblioteca local de videos.");
        }
        processExtractedMedia(staging, videos);

        int videoCount = countVideos(videos);
        if (videoCount <= 0) {
            throw new IOException(
                    "La colección descargada no contiene MP4, M4V, WebM, OGV u OGG reproducibles."
            );
        }

        JSONObject marker = new JSONObject();
        marker.put("tag", RELEASE_TAG);
        marker.put("videoCount", videoCount);
        marker.put("archiveBytes", totalArchiveBytes);
        marker.put("installedAt", System.currentTimeMillis());
        writeSmallText(markerFile(), marker.toString());

        deleteRecursively(staging);
        bootstrapStage = "Biblioteca lista. Iniciando Redink TV...";
    }

    private void downloadAllVolumes(List<ReleaseAsset> assets) throws Exception {
        File cache = archiveCacheDirectory();
        if (!cache.exists() && !cache.mkdirs()) throw new IOException("No se pudo crear la caché de descargas.");

        long verifiedBytes = countVerifiedCacheBytes(assets);
        downloadedBytes.set(verifiedBytes);
        completedVolumes.set(0);
        for (ReleaseAsset asset : assets) {
            File destination = new File(cache, asset.name);
            File marker = new File(cache, asset.name + ".verified");
            if (isVerifiedAsset(destination, marker, asset)) completedVolumes.incrementAndGet();
        }

        ExecutorService workers = Executors.newFixedThreadPool(DOWNLOAD_WORKERS);
        CompletionService<Void> completion = new ExecutorCompletionService<>(workers);
        try {
            for (ReleaseAsset asset : assets) {
                completion.submit(() -> {
                    downloadOneVolume(asset);
                    return null;
                });
            }
            for (int i = 0; i < assets.size(); i++) {
                Future<Void> finished = completion.take();
                finished.get();
            }
        } catch (Exception error) {
            workers.shutdownNow();
            throw error;
        } finally {
            workers.shutdown();
        }
    }

    private void downloadOneVolume(ReleaseAsset asset) throws Exception {
        File cache = archiveCacheDirectory();
        File destination = new File(cache, asset.name);
        File marker = new File(cache, asset.name + ".verified");
        if (isVerifiedAsset(destination, marker, asset)) return;

        if (destination.isFile() && destination.length() == asset.size) {
            String existingHash = sha256(destination);
            if (asset.sha256.equalsIgnoreCase(existingHash)) {
                writeSmallText(marker, asset.sha256);
                downloadedBytes.addAndGet(asset.size);
                completedVolumes.incrementAndGet();
                return;
            }
            destination.delete();
        }

        File temporary = new File(cache, asset.name + ".download");
        if (temporary.exists()) temporary.delete();

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(asset.downloadUrl).openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", "Redink-TV-Android");
            connection.setRequestProperty("Accept", "application/octet-stream");
            connection.setConnectTimeout(45000);
            connection.setReadTimeout(180000);
            connection.setInstanceFollowRedirects(true);

            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub respondió HTTP " + status + " al descargar " + asset.name + ".");
            }

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long received = 0L;
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 OutputStream output = new BufferedOutputStream(new FileOutputStream(temporary))) {
                byte[] buffer = new byte[IO_BUFFER_SIZE];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    digest.update(buffer, 0, count);
                    received += count;
                    downloadedBytes.addAndGet(count);
                }
            }

            if (received != asset.size) {
                throw new IOException(asset.name + ": tamaño incompleto (" + received + "/" + asset.size + " bytes).");
            }
            StringBuilder hash = new StringBuilder();
            for (byte value : digest.digest()) {
                hash.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            if (!asset.sha256.equalsIgnoreCase(hash.toString())) {
                throw new IOException(asset.name + ": la verificación SHA-256 no coincide.");
            }

            if (destination.exists() && !destination.delete()) {
                throw new IOException("No se pudo reemplazar " + asset.name + ".");
            }
            if (!temporary.renameTo(destination)) {
                copyFile(temporary, destination);
                temporary.delete();
            }
            writeSmallText(marker, asset.sha256);
            completedVolumes.incrementAndGet();
        } catch (Exception error) {
            temporary.delete();
            throw error;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void copyFile(File source, File destination) throws IOException {
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             OutputStream output = new BufferedOutputStream(new FileOutputStream(destination))) {
            byte[] buffer = new byte[IO_BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        }
    }

    private void processExtractedMedia(File staging, File videos) throws Exception {
        List<File> nestedZips = new ArrayList<>();
        List<File> stagedFiles = new ArrayList<>();
        collectFiles(staging, stagedFiles);

        for (File file : stagedFiles) {
            if (file.getName().toLowerCase(Locale.ROOT).endsWith(".zip")) nestedZips.add(file);
        }

        int processedZips = 0;
        while (!nestedZips.isEmpty()) {
            if (++processedZips > 20) throw new IOException("La colección contiene demasiados ZIP anidados.");
            List<File> nextZips = new ArrayList<>();
            for (File archive : nestedZips) {
                extractVideoEntriesFromZip(archive, videos, nextZips);
                archive.delete();
            }
            nestedZips = nextZips;
        }

        stagedFiles.clear();
        collectFiles(staging, stagedFiles);
        for (File source : stagedFiles) {
            if (!isSupportedVideo(source)) continue;
            String relative = source.getCanonicalPath().substring(staging.getCanonicalPath().length() + 1);
            relative = relative.replace(File.separatorChar, '/');
            File destination = safeDestination(videos, relative);
            if (destination == null) continue;
            File parent = destination.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();

            if (destination.exists()) destination = uniqueDestination(destination);
            if (!source.renameTo(destination)) copyFile(source, destination);
        }
    }

    private void collectFiles(File directory, List<File> output) {
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) collectFiles(child, output);
            else if (child.isFile()) output.add(child);
        }
    }

    private void extractVideoEntriesFromZip(File archive, File videos, List<File> discoveredZips) throws IOException {
        try (ZipFile zip = new ZipFile(archive)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                String entryName = entry.getName().replace('\\', '/');
                String lower = entryName.toLowerCase(Locale.ROOT);
                if (lower.endsWith(".zip")) {
                    File nested = safeDestination(extractionDirectory(), entryName);
                    if (nested == null) continue;
                    File parent = nested.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (InputStream input = zip.getInputStream(entry);
                         OutputStream output = new BufferedOutputStream(new FileOutputStream(nested))) {
                        byte[] buffer = new byte[IO_BUFFER_SIZE];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                    }
                    discoveredZips.add(nested);
                    continue;
                }
                if (!hasSupportedExtension(entryName)) continue;

                File destination = safeDestination(videos, entryName);
                if (destination == null) continue;
                File parent = destination.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                if (destination.exists()) destination = uniqueDestination(destination);

                File temporary = new File(destination.getAbsolutePath() + ".extracting");
                try (InputStream input = zip.getInputStream(entry);
                     OutputStream output = new BufferedOutputStream(new FileOutputStream(temporary))) {
                    byte[] buffer = new byte[IO_BUFFER_SIZE];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                if (!temporary.renameTo(destination)) {
                    copyFile(temporary, destination);
                    temporary.delete();
                }
            }
        } catch (java.util.zip.ZipException error) {
            throw new IOException("No se pudo abrir el archivo ZIP " + archive.getName() + ".", error);
        }
    }

    private boolean hasSupportedExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : SUPPORTED_EXTENSIONS) {
            if (lower.endsWith(extension)) return true;
        }
        return false;
    }

    private File safeDestination(File base, String relative) throws IOException {
        String normalized = relative.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains("../") || normalized.equals("..")) return null;
        File root = base.getCanonicalFile();
        File destination = new File(root, normalized).getCanonicalFile();
        String prefix = root.getPath() + File.separator;
        return destination.getPath().startsWith(prefix) ? destination : null;
    }

    private File uniqueDestination(File original) {
        if (!original.exists()) return original;
        String name = original.getName();
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        int number = 2;
        File candidate;
        do {
            candidate = new File(original.getParentFile(), stem + " (" + number + ")" + extension);
            number++;
        } while (candidate.exists());
        return candidate;
    }

    private void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        file.delete();
    }

    private WebResourceResponse plainResponse(int status, String reason, String message) {
        byte[] body = message.getBytes(StandardCharsets.UTF_8);
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "text/plain; charset=utf-8");
        headers.put("Content-Length", String.valueOf(body.length));
        headers.put("Cache-Control", "no-store");
        return new WebResourceResponse(
                "text/plain", "UTF-8", status, reason, headers, new ByteArrayInputStream(body)
        );
    }

    private WebResourceResponse serveLocalVideo(WebResourceRequest request) {
        InputStream source = null;
        AssetFileDescriptor descriptor = null;
        try {
            String requestPath = request.getUrl().getEncodedPath();
            if (requestPath == null || !requestPath.startsWith("/videos/")) {
                return plainResponse(404, "Not Found", "Video not found");
            }

            String relative = Uri.decode(requestPath.substring("/videos/".length()));
            if (relative.isEmpty() || relative.startsWith("/") || relative.contains("\\")
                    || relative.equals("..") || relative.startsWith("../")
                    || relative.contains("/../")) {
                return plainResponse(403, "Forbidden", "Forbidden");
            }

            String assetPath = "videos/" + relative;
            descriptor = getAssets().openFd(assetPath);
            long total = descriptor.getLength();
            if (total < 0L) {
                descriptor.close();
                return plainResponse(500, "Internal Server Error", "Video asset has an unknown size");
            }

            long start = 0L;
            long end = Math.max(0L, total - 1L);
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
                if (!matcher.matches() || total == 0L) {
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Content-Range", "bytes */" + total);
                    headers.put("Content-Length", "0");
                    headers.put("Accept-Ranges", "bytes");
                    descriptor.close();
                    return new WebResourceResponse(
                            "text/plain", "UTF-8", 416, "Range Not Satisfiable",
                            headers, new ByteArrayInputStream(new byte[0])
                    );
                }

                String first = matcher.group(1);
                String last = matcher.group(2);
                if (first.isEmpty()) {
                    long suffix = last.isEmpty() ? 0L : Long.parseLong(last);
                    if (suffix <= 0L) {
                        descriptor.close();
                        return plainResponse(416, "Range Not Satisfiable", "");
                    }
                    start = Math.max(0L, total - suffix);
                    end = total - 1L;
                } else {
                    start = Long.parseLong(first);
                    end = last.isEmpty() ? total - 1L : Long.parseLong(last);
                    if (start >= total || end < start) {
                        Map<String, String> headers = new HashMap<>();
                        headers.put("Content-Range", "bytes */" + total);
                        headers.put("Content-Length", "0");
                        headers.put("Accept-Ranges", "bytes");
                        descriptor.close();
                        return new WebResourceResponse(
                                "text/plain", "UTF-8", 416, "Range Not Satisfiable",
                                headers, new ByteArrayInputStream(new byte[0])
                        );
                    }
                    end = Math.min(end, total - 1L);
                }
                status = 206;
            }

            long responseLength = total == 0L ? 0L : end - start + 1L;
            String mime = mimeTypeForAsset(assetPath);
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", mime);
            headers.put("Content-Length", String.valueOf(responseLength));
            headers.put("Accept-Ranges", "bytes");
            headers.put("Cache-Control", "no-store");
            if (status == 206) {
                headers.put("Content-Range", "bytes " + start + "-" + end + "/" + total);
            }

            source = descriptor.createInputStream();
            long remainingSkip = start;
            while (remainingSkip > 0L) {
                long skipped = source.skip(remainingSkip);
                if (skipped <= 0L) {
                    if (source.read() == -1) throw new IOException("No se pudo posicionar el video.");
                    skipped = 1L;
                }
                remainingSkip -= skipped;
            }

            final long rangeLength = responseLength;
            InputStream limited = new FilterInputStream(source) {
                private long remaining = rangeLength;

                @Override
                public int read() throws IOException {
                    if (remaining <= 0L) return -1;
                    int value = super.read();
                    if (value != -1) remaining--;
                    return value;
                }

                @Override
                public int read(byte[] buffer, int offset, int length) throws IOException {
                    if (remaining <= 0L) return -1;
                    int count = super.read(buffer, offset, (int) Math.min((long) length, remaining));
                    if (count > 0) remaining -= count;
                    return count;
                }
            };
            source = null;
            descriptor = null;
            return new WebResourceResponse(
                    mime, null, status, status == 206 ? "Partial Content" : "OK", headers, limited
            );
        } catch (Exception error) {
            if (source != null) {
                try { source.close(); } catch (IOException ignored) {}
            }
            if (descriptor != null) {
                try { descriptor.close(); } catch (IOException ignored) {}
            }
            Log.e("RedinkTV", "Error al servir un video incluido en el APK.", error);
            return plainResponse(404, "Not Found", "Video not found");
        }
    }

    private String mimeTypeForAsset(String path) {
        String name = path.toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp4") || name.endsWith(".m4v")) return "video/mp4";
        if (name.endsWith(".webm")) return "video/webm";
        if (name.endsWith(".ogv") || name.endsWith(".ogg")) return "video/ogg";
        return "application/octet-stream";
    }

    private String mimeType(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp4") || name.endsWith(".m4v")) return "video/mp4";
        if (name.endsWith(".webm")) return "video/webm";
        if (name.endsWith(".ogv") || name.endsWith(".ogg")) return "video/ogg";
        return "application/octet-stream";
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
    }

    @Override
    public void onBackPressed() {
        if (webView == null || !libraryReady) {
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
        bootstrapRunning = false;
        mainHandler.removeCallbacks(progressTicker);
        bootstrapExecutor.shutdownNow();
        if (webView != null) {
            webView.removeJavascriptInterface("RedinkAndroid");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
