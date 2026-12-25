package local.jarvis.desk;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.util.AtomicFile;
import android.webkit.WebView;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.SSLException;

/** Activity lifecycle, idle switching and last working copy. Network work stays off the UI thread. */
final class DeskUpdates {
    private static final long INTERVAL = 5 * 60 * 1000;
    private final DeskActivity desk;
    private final WebView page;
    private final Handler ui = new Handler();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicFile cache;
    private final SharedPreferences prefs;
    private PublicKey signer;
    private int code, rejected;
    private String version, message = "Waiting to check GitHub.";
    private UpdateSource source;
    private UpdateBundle active, pending, trial;
    private boolean foreground, busy, closed, ready, restoring;

    DeskUpdates(DeskActivity desk, WebView page) {
        this.desk = desk;
        this.page = page;
        cache = new AtomicFile(new File(desk.getFilesDir(), "dashboard.update"));
        prefs = desk.getSharedPreferences("updates", Context.MODE_PRIVATE);
    }

    void open() {
        try {
            PackageInfo app = desk.getPackageManager().getPackageInfo(desk.getPackageName(),
                    PackageManager.GET_SIGNATURES);
            code = app.versionCode;
            version = app.versionName;
            rejected = prefs.getInt("rejected-" + code, 0);
            signer = CertificateFactory.getInstance("X.509").generateCertificate(
                    new ByteArrayInputStream(app.signatures[0].toByteArray())).getPublicKey();
            try (InputStream stream = cache.openRead()) {
                UpdateBundle saved = UpdateBundle.verify(UpdateBundle.read(stream, UpdateBundle.MAX_BYTES), signer);
                if (saved.code == code && saved.revision > 1 && saved.revision != rejected) {
                    trial = saved;
                    restoring = true;
                    ui.postDelayed(rollback, 15000);
                }
            }
        } catch (FileNotFoundException firstRun) {
            // The installed APK always includes dashboard 1 for this Android version.
        } catch (Exception invalidCache) {
            message = "Using the dashboard packaged with the app.";
        }
        desk.loadDashboard(trial);
    }

    void resume() {
        foreground = true;
        poll.run();
        trySwitch();
    }

    void pause() {
        foreground = false;
        ui.removeCallbacks(poll);
        ui.removeCallbacks(retry);
    }

    void close() {
        closed = true;
        ui.removeCallbacksAndMessages(null);
        worker.shutdownNow();
    }

    private final Runnable poll = new Runnable() {
        public void run() {
            if (!foreground || closed) return;
            check(false);
            ui.postDelayed(this, INTERVAL);
        }
    };

    private boolean wifi() {
        ConnectivityManager manager = (ConnectivityManager) desk.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo network = manager == null ? null : manager.getActiveNetworkInfo();
        return network != null && network.isConnected() && network.getType() == ConnectivityManager.TYPE_WIFI;
    }

    private int revision() { return active == null ? 1 : active.revision; }

    private void status(String text) {
        message = text;
        if (!ready) return;
        String action = busy ? "busy" : pending != null && pending.code > code ? "install" : "check";
        desk.emit("updates", action + "|Aatmn " + version + " · Dashboard " + revision() + "|" + message);
    }

    private UpdateSource source() throws IOException, GeneralSecurityException {
        if (source == null) {
            try (InputStream root = desk.getAssets().open("isrgrootx1.pem")) {
                source = new UpdateSource(root);
            }
        }
        return source;
    }

    private boolean vocabularyBusy;

    void fetchVocabulary() {
        if (closed || !foreground || vocabularyBusy || !wifi()) return;
        vocabularyBusy = true;
        worker.execute(() -> {
            String result;
            try {
                result = new String(source().fetchVocabulary(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (IOException | GeneralSecurityException | RuntimeException error) {
                result = "";
            }
            final String payload = result;
            ui.post(() -> {
                vocabularyBusy = false;
                if (!closed && !payload.isEmpty()) desk.emit("vocabulary", payload);
            });
        });
    }

    void check(final boolean manual) {
        if (closed || !foreground || busy || trial != null) return;
        if (signer == null) { status("Could not read the app signing certificate."); return; }
        if (!wifi()) { status("Waiting for Wi-Fi. The dashboard works offline."); return; }
        busy = true;
        status("Checking GitHub…");
        worker.execute(() -> {
            try {
                byte[] bytes = source().fetch(false, manual);
                UpdateBundle next = bytes == null ? null : UpdateBundle.verify(bytes, signer);
                ui.post(() -> received(next));
            } catch (SSLException error) {
                failed("Secure connection failed. Check the phone date and Wi-Fi.");
            } catch (GeneralSecurityException error) {
                failed("Signature check failed. Kept the working dashboard.");
            } catch (IOException | RuntimeException error) {
                failed("Couldn’t check GitHub. Will retry on Wi-Fi.");
            }
        });
    }

    private void failed(String text) {
        source = null; // also discard the ETag so an unverified response never counts as current
        ui.post(() -> {
            if (closed) return;
            busy = false;
            status(text);
        });
    }

    private void received(UpdateBundle next) {
        if (closed) return;
        busy = false;
        if (next != null && next.newerThan(code, Math.max(revision(), rejected))) {
            if (pending == null || next.newerThan(pending.code, pending.revision)) pending = next;
        }
        if (pending == null) {
            status(rejected > revision() ? "Skipped a dashboard that failed to start." : "Up to date.");
        } else if (pending.code > code) {
            status("App update available. Android will ask you to confirm.");
        } else {
            status("Dashboard " + pending.revision + " ready. Close settings and leave Aatmn idle to apply.");
            trySwitch();
        }
    }

    private final Runnable retry = this::trySwitch;

    private void trySwitch() {
        ui.removeCallbacks(retry);
        if (!ready || !foreground || closed || pending == null || pending.code != code) return;
        page.evaluateJavascript("window.aatmnCanUpdate && window.aatmnCanUpdate()", value -> {
            if (!ready || !foreground || closed || pending == null || pending.code != code) return;
            if (!"true".equals(value)) {
                ui.postDelayed(retry, 5000);
                return;
            }
            trial = pending;
            pending = null;
            ready = false;
            ui.postDelayed(rollback, 15000);
            desk.loadDashboard(trial);
        });
    }

    // Only the end of a successfully initialized dashboard reports readiness.
    void loaded() {
        if (closed || ready) return;
        ready = true;
        ui.removeCallbacks(rollback);
        if (trial != null) {
            final UpdateBundle accepted = trial;
            trial = null;
            active = accepted;
            if (pending != null && pending.code == code && pending.revision <= revision()) pending = null;
            message = "Dashboard loaded.";
            if (restoring) {
                restoring = false;
                check(false);
            } else worker.execute(() -> save(accepted));
        }
        status(message);
        trySwitch();
    }

    private void save(UpdateBundle accepted) {
        FileOutputStream out = null;
        try {
            out = cache.startWrite();
            out.write(accepted.encoded);
            cache.finishWrite(out);
        } catch (IOException error) {
            if (out != null) cache.failWrite(out);
            ui.post(() -> { if (!closed) status("Updated for this session. Couldn’t save the offline copy."); });
        }
    }

    private final Runnable rollback = this::restore;

    private void restore() {
        if (closed || trial == null) return;
        rejected = trial.revision;
        prefs.edit().putInt("rejected-" + code, rejected).apply();
        trial = null;
        restoring = false;
        message = "Update failed to start. Restored the working dashboard.";
        desk.loadDashboard(active);
    }

    void install() {
        if (closed || !foreground || busy || pending == null || pending.code <= code) return;
        if (!wifi()) { status("Connect to Wi-Fi to download the app update."); return; }
        final UpdateBundle target = pending;
        busy = true;
        status("Downloading the signed app…");
        worker.execute(() -> {
            try {
                byte[] apk = source().fetch(true, true);
                if (!target.matchesApk(apk)) {
                    failed("The APK does not match the signed update. Check again in a few minutes.");
                    return;
                }
                InstallResult.request(desk.getApplicationContext(), apk);
                ui.post(() -> {
                    if (closed) return;
                    busy = false;
                    status("Confirm the update in Android. You can retry if cancelled.");
                });
            } catch (Exception error) {
                failed("Couldn’t start Android installation. Retry or use the signed APK.");
            }
        });
    }
}
