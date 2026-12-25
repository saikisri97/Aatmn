package local.jarvis.desk;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

public final class PowerReceiver extends BroadcastReceiver {
    static final String SETTINGS = "desk";
    static final String AUTO_OPEN = "openOnPower";

    @Override public void onReceive(Context context, Intent event) {
        if (!context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
                .getBoolean(AUTO_OPEN, false)) return;
        if (Intent.ACTION_BOOT_COMPLETED.equals(event.getAction())) {
            Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery == null || battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) return;
        } else if (!Intent.ACTION_POWER_CONNECTED.equals(event.getAction())) {
            return;
        }
        Intent launch = new Intent(context, DeskActivity.class);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        context.startActivity(launch);
    }
}
