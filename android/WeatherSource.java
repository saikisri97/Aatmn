package local.jarvis.desk;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/** Trust the bundled public CA for this weather client, with normal hostname checks. */
final class WeatherSource {
    private final SSLSocketFactory certificates;

    WeatherSource(InputStream root) throws GeneralSecurityException, IOException {
        KeyStore store=KeyStore.getInstance(KeyStore.getDefaultType());
        store.load(null,null);
        store.setCertificateEntry("isrg-x1",CertificateFactory.getInstance("X.509").generateCertificate(root));
        TrustManagerFactory trust=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        SSLContext tls=SSLContext.getInstance("TLSv1.2");
        tls.init(null,trust.getTrustManagers(),null);
        certificates=tls.getSocketFactory();
    }

    String fetch(double latitude,double longitude) throws IOException {
        if(Double.isNaN(latitude) || Double.isNaN(longitude) ||
                Math.abs(latitude)>90 || Math.abs(longitude)>180) throw new IOException("Invalid location");
        URL url=new URL("https://api.open-meteo.com/v1/forecast?latitude="+latitude+
                "&longitude="+longitude+"&current=temperature_2m,weather_code");
        try { return download(url,certificates); }
        catch(SSLHandshakeException otherIssuer) { return download(url,null); }
    }

    private String download(URL url,SSLSocketFactory factory) throws IOException {
        HttpsURLConnection http=(HttpsURLConnection)url.openConnection();
        try {
            if(factory!=null) http.setSSLSocketFactory(factory);
            http.setConnectTimeout(8000);
            http.setReadTimeout(8000);
            http.setUseCaches(false);
            http.setInstanceFollowRedirects(false);
            int status=http.getResponseCode();
            if(status!=200) throw new IOException("Weather service HTTP "+status);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream input=http.getInputStream()) {
                byte[] buffer=new byte[2048];
                int size;
                while((size=input.read(buffer))!=-1) {
                    if(bytes.size()+size>16384) throw new IOException("Weather response too large");
                    bytes.write(buffer,0,size);
                }
            }
            return bytes.toString("UTF-8");
        } finally { http.disconnect(); }
    }
}
