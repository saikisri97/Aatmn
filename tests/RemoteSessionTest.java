package local.jarvis.desk;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

public final class RemoteSessionTest {
    public static void main(String[] args) throws Exception {
        AtomicInteger commands = new AtomicInteger();
        ClipSession session = new ClipSession(InetAddress.getByName("127.0.0.1"),
                "<title>Remote</title>".getBytes(StandardCharsets.UTF_8), action -> {
            if (!"today".equals(action)) return false;
            commands.incrementAndGet();
            return true;
        });
        Thread server = new Thread(session);
        server.start();
        try {
            String address = session.address();
            assert request(address, "/", "GET", null, null, 200).contains("Remote");
            request(address, "/control/today", "POST", null, null, 403);
            request(address, "/pair", "POST", "X-Aatmn-Code", "bad", 403);
            String token = request(address, "/pair", "POST", "X-Aatmn-Code", session.code(), 200);
            assert token.matches("[0-9a-f]{48}");
            request(address, "/pair", "POST", "X-Aatmn-Code", session.code(), 409);
            request(address, "/control/today", "POST", "X-Aatmn-Remote", token, 200);
            request(address, "/control/unsupported", "POST", "X-Aatmn-Remote", token, 400);
            request(address, "/read", "POST", "X-Aatmn-Remote", token, 404);
            assert commands.get() == 1;
        } finally {
            session.close();
            server.join(2000);
        }
        assert !server.isAlive();
        System.out.println("PASS remote pairing, command authorization, isolation, and shutdown");
    }

    private static String request(String address, String path, String method, String header, String value, int expected)
            throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address + path).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(2000);
            if (header != null) connection.setRequestProperty(header, value);
            int status = connection.getResponseCode();
            assert status == expected : path + " returned " + status;
            if (status != 200) return "";
            try (var input = connection.getInputStream()) {
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }
}
