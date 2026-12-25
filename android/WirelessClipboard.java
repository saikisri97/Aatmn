package local.jarvis.desk;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.webkit.JavascriptInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;

public final class WirelessClipboard {
    private final Context context;
    private final WifiManager wifi;
    private final ClipboardManager clipboard;
    private ClipSession session;
    private int boundIp;
    private boolean foreground;

    WirelessClipboard(Context context) {
        this.context = context;
        wifi = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
    }

    synchronized void setForeground(boolean active) {
        foreground = active;
        if (!active) stop();
    }

    private int currentIp() {
        WifiInfo info = wifi == null ? null : wifi.getConnectionInfo();
        return info == null ? 0 : info.getIpAddress();
    }

    @JavascriptInterface public synchronized String start() {
        if (!foreground) return "Keep Jarvis open to start sharing.";
        stop();
        boundIp = currentIp();
        if (boundIp == 0) return "Connect the Xperia to your home Wi-Fi first.";
        byte[] address = new byte[4];
        for (int i = 0; i < 4; i++) address[i] = (byte) (boundIp >>> (8 * i));
        try (InputStream source = context.getAssets().open("clipboard.html")) {
            InetAddress local = InetAddress.getByAddress(address);
            if (!local.isSiteLocalAddress()) return "Connect to private Wi-Fi with an IPv4 address.";
            ByteArrayOutputStream page = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = source.read(buffer)) != -1) page.write(buffer, 0, count);
            session = new ClipSession(local, page.toByteArray());
            new Thread(session, "Jarvis clipboard").start();
            return "";
        } catch (IOException | SecurityException error) {
            stop();
            return "Could not open sharing. Check Wi-Fi and try again.";
        }
    }

    @JavascriptInterface public synchronized void stop() {
        if (session != null) session.close();
        session = null;
    }

    @JavascriptInterface public synchronized String status() {
        if (session == null) return "";
        if (boundIp != currentIp() || session.secondsLeft() == 0) {
            stop();
            return "";
        }
        return session.address() + "|" + session.code() + "|" + session.secondsLeft() + "|" + session.revision();
    }

    @JavascriptInterface public synchronized String read() {
        return session == null ? "" : session.read();
    }

    @JavascriptInterface public synchronized int send(int revision, String text) {
        return session == null ? 410 : session.put(revision, text);
    }

    @JavascriptInterface public String paste() {
        ClipData data = clipboard.getPrimaryClip();
        if (data == null || data.getItemCount() == 0) return "";
        CharSequence value = data.getItemAt(0).getText();
        if (value == null || value.length() > 65536) return "";
        return value.toString();
    }

    @JavascriptInterface public void copy(String value) {
        clipboard.setPrimaryClip(ClipData.newPlainText("Jarvis", value));
    }
}
