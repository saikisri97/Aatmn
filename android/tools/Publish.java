package local.jarvis.desk;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.jar.JarFile;
import java.util.jar.JarEntry;

/** Build tool only. Never packaged into the app. */
public final class Publish {
    private static final String PIN = "0e5c7091f884af4b05de43f80ca2de63c6374fe742236b9bfa617d27cc8a5532";

    private static byte[] hash(byte[] bytes) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(bytes);
    }

    private static byte[] sign(byte[] payload) throws Exception {
        Path keys = Path.of(".jarvis-signing");
        char[] password = Files.readString(keys.resolve("password")).trim().toCharArray();
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(keys.resolve("desk.p12"))) {
            store.load(input, password);
        }
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign((PrivateKey) store.getKey("desk", password));
        Arrays.fill(password, '\0');
        signature.update(payload);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(payload);
        out.write(signature.sign());
        return out.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        boolean publish = args[0].equals("sign");
        Path root = Path.of(args[1]);
        Path apk = root.resolve("release/Aatmn.apk");
        Path bundle = root.resolve("release/Aatmn.update");
        byte[] html = Files.readAllBytes(root.resolve("Aatmn.html"));
        byte[] clip = Files.readAllBytes(root.resolve("android/clipboard.html"));
        byte[] apkBytes = Files.readAllBytes(apk);
        if (apkBytes.length > UpdateBundle.APK_LIMIT) throw new Exception("APK exceeds download limit");
        PublicKey key;
        int code;
        try (JarFile jar = new JarFile(apk.toFile(), true)) {
            JarEntry entry = jar.getJarEntry("assets/native-code");
            try (InputStream stream = jar.getInputStream(entry)) {
                code = Integer.parseInt(new String(stream.readAllBytes()).trim());
            }
            var cert = entry.getCertificates()[0];
            if (!PIN.equals(HexFormat.of().formatHex(hash(cert.getEncoded()))))
                throw new Exception("Unexpected APK certificate");
            key = cert.getPublicKey();
        }
        if (!Files.readString(root.resolve("android/AndroidManifest.xml"))
                .contains("android:versionCode=\"" + code + "\""))
            throw new Exception("Build and stage the release APK for this version first");
        if (publish) {
            int revision = 1;
            if (Files.exists(bundle)) {
                UpdateBundle before = UpdateBundle.verify(Files.readAllBytes(bundle), key);
                if (before.code > code || (before.code == code && !before.matchesApk(apkBytes)))
                    throw new Exception("Increase android:versionCode for a new APK");
                if (before.code == code) revision = Math.addExact(before.revision, 1);
            }
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(raw);
            out.writeInt(UpdateBundle.MAGIC);
            out.writeInt(code);
            out.writeInt(revision);
            out.write(hash(apkBytes));
            out.writeInt(html.length);
            out.write(html);
            out.write(clip);
            Files.write(bundle, sign(raw.toByteArray()));
        }
        UpdateBundle current = UpdateBundle.verify(Files.readAllBytes(bundle), key);
        if (current.code != code || !current.matchesApk(apkBytes) ||
                !Arrays.equals(html, current.html.getBytes(java.nio.charset.StandardCharsets.UTF_8)) ||
                !Arrays.equals(clip, current.clipboard))
            throw new Exception("Stale update. Run bash android/publish-dashboard.sh with the changes staged.");
        if (current.revision == 1) {
            try (JarFile jar = new JarFile(apk.toFile(), true)) {
                if (!Arrays.equals(html, jar.getInputStream(jar.getJarEntry("assets/Aatmn.html")).readAllBytes()) ||
                        !Arrays.equals(clip, jar.getInputStream(jar.getJarEntry("assets/clipboard.html")).readAllBytes()))
                    throw new Exception("Dashboard 1 must match the APK. Rebuild and stage the release.");
            }
        }
        System.out.println("Verified signed Aatmn update · Android code " + code + " · Dashboard " + current.revision);
    }
}
