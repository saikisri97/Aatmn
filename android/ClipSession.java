package local.jarvis.desk;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** One foreground, time-limited text exchange on a specific Wi-Fi address. */
final class ClipSession implements Runnable {
    private static final int MAX_BYTES = 65536;
    private static final long LIFETIME = TimeUnit.MINUTES.toNanos(15);
    interface Remote { boolean command(String action); }
    private final long started = System.nanoTime();
    private final ServerSocket server;
    private final byte[] clientPage;
    private final String host;
    private final String code;
    private String text = "";
    private int revision;
    private int failures;
    private final Remote remote;
    private volatile String remoteToken;

    ClipSession(InetAddress address, byte[] clientPage) throws IOException {
        this(address, clientPage, null);
    }

    ClipSession(InetAddress address, byte[] clientPage, Remote remote) throws IOException {
        if (!address.isSiteLocalAddress() && !address.isLoopbackAddress()) {
            throw new IOException("Use a private Wi-Fi address.");
        }
        code = String.format(Locale.US, "%08d", new SecureRandom().nextInt(100000000));
        this.clientPage = clientPage;
        this.remote = remote;
        server = new ServerSocket(0, 4, address);
        server.setSoTimeout(1000);
        host = address.getHostAddress() + ":" + server.getLocalPort();
    }

    String address() { return "http://" + host; }
    String code() { return code; }
    synchronized int revision() { return revision; }

    long secondsLeft() {
        long left = LIFETIME - (System.nanoTime() - started);
        return server.isClosed() ? 0 : Math.max(0, TimeUnit.NANOSECONDS.toSeconds(left));
    }

    synchronized void close() {
        text = "";
        remoteToken = null;
        try {
            server.close();
        } catch (IOException ignored) {}
    }

    // Reading and replacing use the same revision check on the phone and in the browser.
    synchronized String read() {
        return secondsLeft() > 0 ? revision + "\n" + text : "";
    }

    synchronized int put(int expected, String value) {
        if (secondsLeft() <= 0) return 410;
        if (revision != expected) return 409;
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) return 413;
        text = value;
        revision++;
        return 200;
    }

    @Override public void run() {
        try {
            while (secondsLeft() > 0) {
                try (Socket client = server.accept()) {
                    if (!client.getInetAddress().isSiteLocalAddress() &&
                            !client.getInetAddress().isLoopbackAddress()) continue;
                    client.setSoTimeout(3000);
                    serve(client);
                } catch (SocketTimeoutException ignored) {
                    // Recheck expiry even when idle.
                } catch (IOException ignored) {
                    if (server.isClosed()) break;
                }
            }
        } finally {
            close();
        }
    }

    private void serve(Socket client) throws IOException {
        InputStream input = new BufferedInputStream(client.getInputStream());
        OutputStream output = client.getOutputStream();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        int tail = 0;
        while (tail != 0x0d0a0d0a) {
            int b = input.read();
            if (b < 0 || header.size() >= 8192 || System.nanoTime() > deadline) return;
            header.write(b);
            tail = (tail << 8) | b;
        }
        String[] lines = header.toString("US-ASCII").split("\r\n");
        if (lines.length < 2) return;
        Map<String, String> fields = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon < 1) return;
            String name = lines[i].substring(0, colon).trim().toLowerCase(Locale.US);
            if (fields.put(name, lines[i].substring(colon + 1).trim()) != null) return;
        }
        if (!host.equals(fields.get("host")) || fields.containsKey("transfer-encoding") ||
                (fields.containsKey("origin") && !address().equals(fields.get("origin")))) {
            reply(output, 403, null);
            return;
        }
        if ("GET / HTTP/1.1".equals(lines[0])) {
            reply(output, 200, clientPage);
            return;
        }
        if (remote != null) {
            serveRemote(output, lines[0], fields);
            return;
        }
        boolean writing = "POST /write HTTP/1.1".equals(lines[0]);
        if (!writing && !"POST /read HTTP/1.1".equals(lines[0])) {
            reply(output, 404, null);
            return;
        }
        if (!code.equals(fields.get("x-jarvis-code"))) {
            if (++failures >= 5) close();
            reply(output, secondsLeft() > 0 ? 403 : 410, null);
            return;
        }
        if (secondsLeft() <= 0) {
            reply(output, 410, null);
            return;
        }
        if (!writing) {
            reply(output, 200, read().getBytes(StandardCharsets.UTF_8));
            return;
        }
        int size, expected;
        try {
            size = Integer.parseInt(fields.get("content-length"));
            expected = Integer.parseInt(fields.get("x-revision"));
        } catch (NumberFormatException badRequest) {
            reply(output, 400, null);
            return;
        }
        if (size < 0 || size > MAX_BYTES) {
            reply(output, 413, null);
            return;
        }
        byte[] body = new byte[size];
        int offset = 0;
        while (offset < size) {
            int count = input.read(body, offset, size - offset);
            if (count < 0 || System.nanoTime() > deadline) return;
            offset += count;
        }
        reply(output, put(expected, new String(body, StandardCharsets.UTF_8)), null);
    }

    private void serveRemote(OutputStream output, String request, Map<String, String> fields)
            throws IOException {
        if (secondsLeft() <= 0) { reply(output, 410, null); return; }
        if (fields.containsKey("content-length") && !"0".equals(fields.get("content-length"))) {
            reply(output, 400, null);
            return;
        }
        if ("POST /pair HTTP/1.1".equals(request)) {
            if (remoteToken != null) { reply(output, 409, null); return; }
            if (!code.equals(fields.get("x-aatmn-code"))) {
                if (++failures >= 5) close();
                reply(output, secondsLeft() > 0 ? 403 : 410, null);
                return;
            }
            byte[] random = new byte[24];
            new SecureRandom().nextBytes(random);
            StringBuilder token = new StringBuilder(48);
            for (byte value : random) token.append(String.format(Locale.US, "%02x", value & 255));
            remoteToken = token.toString();
            reply(output, 200, remoteToken.getBytes(StandardCharsets.US_ASCII));
            return;
        }
        String prefix = "POST /control/", suffix = " HTTP/1.1";
        if (!request.startsWith(prefix) || !request.endsWith(suffix)) {
            reply(output, 404, null);
            return;
        }
        String token = remoteToken;
        if (token == null || !token.equals(fields.get("x-aatmn-remote"))) {
            reply(output, 403, null);
            return;
        }
        String action = request.substring(prefix.length(), request.length() - suffix.length());
        reply(output, remote.command(action) ? 200 : 400, null);
    }

    private void reply(OutputStream output, int status, byte[] body) throws IOException {
        if (body == null) body = new byte[0];
        String type = body == clientPage ? "text/html" : "text/plain";
        String header = "HTTP/1.1 " + status + (status == 200 ? " OK" : " Error") + "\r\n" +
                "Content-Type: " + type + "; charset=utf-8\r\n" +
                "Content-Length: " + body.length + "\r\nConnection: close\r\n" +
                "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\n" +
                "X-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\n" +
                "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; " +
                "style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'\r\n\r\n";
        output.write(header.getBytes(StandardCharsets.US_ASCII));
        output.write(body);
        output.flush();
    }
}
