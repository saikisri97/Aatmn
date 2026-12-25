package local.jarvis.desk;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;

/** Only reached from the explicit "Install app update" button and the system installer. */
public final class InstallResult extends BroadcastReceiver {
    static void request(Context app, byte[] apk) throws IOException {
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(app.getPackageName());
        params.setSize(apk.length);
        int id = installer.createSession(params);
        boolean committed = false;
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (OutputStream out = session.openWrite("base.apk", 0, apk.length)) {
                out.write(apk);
                session.fsync(out);
            }
            PendingIntent result = PendingIntent.getBroadcast(app, id,
                    new Intent(app, InstallResult.class), PendingIntent.FLAG_UPDATE_CURRENT);
            session.commit(result.getIntentSender());
            committed = true;
        } finally {
            if (!committed) installer.abandonSession(id);
        }
    }

    @Override public void onReceive(Context app, Intent result) {
        int status = result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_SUCCESS) return;
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = result.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                try {
                    app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                } catch (RuntimeException unavailable) {
                    // Some ROMs only offer the file manager installation route.
                }
            }
        }
        Toast.makeText(app, "Aatmn update not installed. Retry in Desk settings or use the signed APK.",
                Toast.LENGTH_LONG).show();
    }
}
