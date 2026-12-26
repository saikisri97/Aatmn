package local.jarvis.desk;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/** Fixed endpoints. Retain hostname checks, reject redirects and never use a WebView for downloads. */
final class UpdateSource {
    private static final String RAW = "https://raw.githubusercontent.com/saikisri97/Aatmn/";
    private static final String MAIN_HEAD = "https://api.github.com/repos/saikisri97/Aatmn/commits/main";
    private static final String VOCABULARY = "https://raw.githubusercontent.com/saikisri97/Aatmn/vocabulary-feed/german.json";
    private final SSLSocketFactory github;
    private String etag;
    private String checkedRef;

    UpdateSource(InputStream root) throws GeneralSecurityException, IOException {
        // Stock Android 5.1 predates ISRG Root X1. Scope the additional CA to this client.
        KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
        store.load(null, null);
        store.setCertificateEntry("isrg-x1", CertificateFactory.getInstance("X.509").generateCertificate(root));
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, trust.getTrustManagers(), null);
        github = context.getSocketFactory();
    }

    byte[] fetch(boolean apk, boolean force) throws IOException {
        String ref = checkedRef;
        if (!apk || ref == null) {
            try {
                ref = resolveMain(force);
            } catch (IOException unavailable) {
                ref = "main";
            }
        }
        try {
            return fetchRelease(apk, force, ref);
        } catch (IOException unavailable) {
            if ("main".equals(ref)) throw unavailable;
            return fetchRelease(apk, force, "main");
        }
    }

    private byte[] fetchRelease(boolean apk, boolean force, String ref) throws IOException {
        try {
            return download(apk, force, ref, github);
        } catch (SSLHandshakeException otherIssuer) {
            return download(apk, force, ref, null);
        }
    }

    String resolveMain(boolean force) throws IOException {
        URL url = new URL(MAIN_HEAD + (force ? "?check=" + System.currentTimeMillis() : ""));
        try {
            return readCommit(url, github);
        } catch (SSLHandshakeException otherIssuer) {
            return readCommit(url, null);
        }
    }

    private String readCommit(URL url, SSLSocketFactory factory) throws IOException {
        HttpsURLConnection http = (HttpsURLConnection) url.openConnection();
        try {
            if (factory != null) http.setSSLSocketFactory(factory);
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(5000);
            http.setReadTimeout(5000);
            http.setRequestProperty("Accept", "application/vnd.github.sha");
            http.setRequestProperty("User-Agent", "Aatmn-Android-Updater");
            int status = http.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("GitHub commit HTTP " + status);
            try (InputStream input = http.getInputStream()) {
                String sha = new String(UpdateBundle.read(input, 128), StandardCharsets.US_ASCII).trim();
                if (!sha.matches("[0-9a-f]{40}")) throw new IOException("Invalid GitHub commit SHA");
                return sha;
            }
        } finally {
            http.disconnect();
        }
    }

    byte[] fetchVocabulary() throws IOException {
        URL url = new URL(VOCABULARY);
        try {
            return downloadVocabulary(url, github);
        } catch (SSLHandshakeException otherIssuer) {
            return downloadVocabulary(url, null);
        }
    }

    private byte[] downloadVocabulary(URL url, SSLSocketFactory factory) throws IOException {
        HttpsURLConnection http = (HttpsURLConnection) url.openConnection();
        try {
            if (factory != null) http.setSSLSocketFactory(factory);
            http.setInstanceFollowRedirects(false);
            http.setConnectTimeout(8000);
            http.setReadTimeout(8000);
            if (http.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Vocabulary feed unavailable");
            }
            try (InputStream input = http.getInputStream()) {
                return UpdateBundle.read(input, 128 * 1024);
            }
        } finally {
            http.disconnect();
        }
    }

    private byte[] download(boolean apk, boolean force, String ref, SSLSocketFactory factory) throws IOException {
        String suffix = apk ? "apk" : "update";
        URL url = new URL(RAW + ref + "/release/Aatmn." + suffix +
                (force && "main".equals(ref) ? "?check=" + System.currentTimeMillis() : ""));
        boolean conditional = !apk && !force && ref.equals(checkedRef) && etag != null;
        HttpsURLConnection http = (HttpsURLConnection) url.openConnection();
        try {
            if (factory != null) http.setSSLSocketFactory(factory);
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(12000);
            http.setReadTimeout(15000);
            if (conditional) http.setRequestProperty("If-None-Match", etag);
            int status = http.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_MODIFIED && conditional) return null;
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + status);
            try (InputStream stream = http.getInputStream()) {
                byte[] bytes = UpdateBundle.read(stream, apk ? UpdateBundle.APK_LIMIT : UpdateBundle.MAX_BYTES);
                if (!apk) {
                    etag = http.getHeaderField("ETag");
                    checkedRef = ref;
                }
                return bytes;
            }
        } finally {
            http.disconnect();
        }
    }
}
