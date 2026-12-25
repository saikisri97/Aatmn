package local.jarvis.desk;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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
    private static final String RELEASE = "https://raw.githubusercontent.com/saikisri97/Aatmn/main/release/Aatmn.";
    private static final String VOCABULARY = "https://raw.githubusercontent.com/saikisri97/Aatmn/vocabulary-feed/german.json";
    private final SSLSocketFactory github;
    private String etag;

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
        try {
            return download(apk, force, github);
        } catch (SSLHandshakeException otherIssuer) {
            return download(apk, force, null); // try the platform trust store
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

    private byte[] download(boolean apk, boolean force, SSLSocketFactory factory) throws IOException {
        String suffix = apk ? "apk" : "update";
        URL url = new URL(RELEASE + suffix + (force ? "?check=" + System.currentTimeMillis() : ""));
        HttpsURLConnection http = (HttpsURLConnection) url.openConnection();
        try {
            if (factory != null) http.setSSLSocketFactory(factory);
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(12000);
            http.setReadTimeout(15000);
            if (!apk && !force && etag != null) http.setRequestProperty("If-None-Match", etag);
            int status = http.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_MODIFIED && !apk && !force && etag != null) return null;
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + status);
            try (InputStream stream = http.getInputStream()) {
                byte[] bytes = UpdateBundle.read(stream, apk ? UpdateBundle.APK_LIMIT : UpdateBundle.MAX_BYTES);
                if (!apk) etag = http.getHeaderField("ETag");
                return bytes;
            }
        } finally {
            http.disconnect();
        }
    }
}
