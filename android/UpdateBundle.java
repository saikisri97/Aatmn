package local.jarvis.desk;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.util.Arrays;

/** The two pages are a single, signed snapshot. No script links or paths come from the network. */
final class UpdateBundle {
    static final int MAGIC = 0x41415401; // AAT, format 1
    static final int SIGNATURE_BYTES = 256; // existing 2048-bit RSA app certificate
    static final int MAX_BYTES = 1024 * 1024;
    static final int APK_LIMIT = 8 * MAX_BYTES;

    final int code, revision;
    final byte[] apkDigest, clipboard, encoded;
    final String html;

    static UpdateBundle verify(byte[] bytes, PublicKey key) throws GeneralSecurityException, IOException {
        int length = bytes.length - SIGNATURE_BYTES;
        if (length <= 48 || bytes.length > MAX_BYTES) throw new IOException("Invalid update length");
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key);
        verifier.update(bytes, 0, length);
        if (!verifier.verify(bytes, length, SIGNATURE_BYTES)) throw new SignatureException("Untrusted update");
        return new UpdateBundle(bytes, length);
    }

    private UpdateBundle(byte[] bytes, int length) throws IOException {
        ByteBuffer data = ByteBuffer.wrap(bytes, 0, length);
        if (data.getInt() != MAGIC) throw new IOException("Unknown update format");
        code = data.getInt();
        revision = data.getInt();
        apkDigest = new byte[32];
        data.get(apkDigest);
        int size = data.getInt();
        if (code < 1 || revision < 1 || size <= 0 || size >= data.remaining())
            throw new IOException("Invalid dashboard");
        html = new String(bytes, data.position(), size, StandardCharsets.UTF_8);
        clipboard = Arrays.copyOfRange(bytes, data.position() + size, length);
        encoded = bytes;
    }

    boolean matchesApk(byte[] apk) throws GeneralSecurityException {
        return MessageDigest.isEqual(apkDigest, MessageDigest.getInstance("SHA-256").digest(apk));
    }

    boolean newerThan(int installedCode, int installedRevision) {
        return code > installedCode || (code == installedCode && revision > installedRevision);
    }

    static byte[] read(InputStream source, int limit) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = source.read(buffer)) != -1) {
            if (n > limit - data.size()) throw new IOException("Download too large");
            data.write(buffer, 0, n);
        }
        return data.toByteArray();
    }
}
