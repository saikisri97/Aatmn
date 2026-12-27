package local.jarvis.desk;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;

/** Separate, foreground-only Wi-Fi remote with no read access to dashboard data. */
final class DockRemote {
    private final DeskActivity desk;
    private final WifiManager wifi;
    private final ConnectivityManager network;
    private boolean foreground;
    private ClipSession session;
    private int boundIp;
    private long generation;

    DockRemote(DeskActivity desk) {
        this.desk = desk;
        Context context = desk.getApplicationContext();
        wifi = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        network = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    private int wifiIp() {
        NetworkInfo active = network == null ? null : network.getActiveNetworkInfo();
        if (active == null || !active.isConnected() || active.getType() != ConnectivityManager.TYPE_WIFI) return 0;
        WifiInfo info = wifi == null ? null : wifi.getConnectionInfo();
        return info == null ? 0 : info.getIpAddress();
    }

    synchronized void setForeground(boolean active) {
        foreground = active;
        if (!active) stop();
    }

    synchronized String start() {
        if (!foreground) return "Keep Aatmn open to start the remote.";
        stop();
        boundIp = wifiIp();
        if (boundIp == 0) return "Connect the Sony to your home Wi-Fi first.";
        byte[] address = new byte[4];
        for (int i = 0; i < address.length; i++) address[i] = (byte) (boundIp >>> (8 * i));
        try (InputStream html = desk.getAssets().open("remote.html")) {
            InetAddress local = InetAddress.getByAddress(address);
            if (!local.isSiteLocalAddress()) return "The remote needs a private Wi-Fi IPv4 address.";
            final long id = generation;
            session = new ClipSession(local, UpdateBundle.read(html, 32768), action -> dispatch(id, action));
            new Thread(session, "Aatmn Wi-Fi remote").start();
            return "";
        } catch (IOException | SecurityException error) {
            stop();
            return "Could not start the remote. Check Wi-Fi and try again.";
        }
    }

    synchronized void stop() {
        generation++;
        if (session != null) session.close();
        session = null;
    }

    private synchronized boolean active(long id) {
        return foreground && id == generation && session != null &&
                session.secondsLeft() > 0 && boundIp == wifiIp();
    }

    synchronized String status() {
        if (!active(generation)) {
            if (session != null) stop();
            return "";
        }
        return session.address() + "|" + session.code() + "|" + session.secondsLeft();
    }

    private boolean dispatch(long id, String action) {
        switch (action) {
            case "today": case "desk": case "companion":
            case "light": case "dark": case "pause": case "resume": case "replay": case "calendar":
                if (!active(id)) return false;
                desk.runOnUiThread(() -> {
                    if (active(id)) desk.emit("remote", action);
                });
                return true;
            default:
                return false;
        }
    }
}
