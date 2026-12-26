package local.jarvis.desk;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.jar.JarFile;

/** Run after checking the publisher fingerprint. Uses the same reader and network code as Android. */
public final class UpdateTest {
    private static void rejected(byte[] bytes, PublicKey key) throws Exception {
        try {
            UpdateBundle.verify(bytes, key);
            throw new AssertionError("Accepted damaged update");
        } catch (GeneralSecurityException | IOException expected) {
            // Expected on both invalid headers and signature errors.
        }
    }

    public static void main(String[] args) throws Exception {
        Path apk = Path.of("release/Aatmn.apk");
        PublicKey key;
        try (JarFile jar = new JarFile(apk.toFile(), true)) {
            var entry = jar.getJarEntry("assets/native-code");
            try (InputStream input = jar.getInputStream(entry)) {
                input.readAllBytes();
            }
            key = entry.getCertificates()[0].getPublicKey();
        }
        byte[] bytes = Files.readAllBytes(Path.of("release/Aatmn.update"));
        UpdateBundle current = UpdateBundle.verify(bytes, key);
        assert !current.newerThan(current.code, current.revision);
        assert !current.newerThan(current.code + 1, 1);
        assert !current.newerThan(current.code, current.revision + 1);
        assert current.newerThan(current.code - 1, 99);
        assert current.newerThan(current.code, current.revision - 1);
        rejected(new byte[0], key);
        rejected(Arrays.copyOf(bytes, bytes.length - 1), key);
        for (int position : new int[]{0, 7, 11, 12, 49, bytes.length - 257, bytes.length - 1}) {
            byte[] damaged = bytes.clone();
            damaged[position] ^= 1;
            rejected(damaged, key);
        }
        try {
            UpdateBundle.read(new ByteArrayInputStream(bytes), bytes.length - 1);
            throw new AssertionError("Exceeded size cap");
        } catch (IOException expected) {}
        assert !current.matchesApk(bytes);
        System.out.println("Passed signature, truncation, version, APK digest and size checks.");
        if (args.length > 0 && args[0].equals("live")) {
            UpdateSource source;
            try (InputStream root = Files.newInputStream(Path.of("android/isrgrootx1.pem"))) {
                source = new UpdateSource(root);
            }
            String head = source.resolveMain(true);
            byte[] live = source.fetch(false, true);
            UpdateBundle candidate = UpdateBundle.verify(live, key);
            assert Arrays.equals(live, bytes) : "GitHub has a different release";
            assert candidate.matchesApk(source.fetch(true, true)) : "GitHub APK differs";
            byte[] followUp = source.fetch(false, false);
            if (followUp != null) UpdateBundle.verify(followUp, key);
            System.out.println("Verified GitHub main commit " + head + ", dashboard " + candidate.revision + " and APK over TLS 1.2. " +
                (followUp == null ? "ETag returned 304." : "Follow-up download signed."));
        }
    }
}
