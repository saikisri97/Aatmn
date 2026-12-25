package local.jarvis.desk;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;

import java.util.Arrays;

/** Sample hardware independently of the slower display refresh. Runs on the UI thread. */
final class DeskSensors implements SensorEventListener, Runnable {
    private final DeskActivity desk;
    private final SensorManager sensors;
    private final Handler handler = new Handler();
    private final float[] values = new float[12];
    private boolean lab, companion, gestures, seenFar;
    private long nearSince;

    DeskSensors(DeskActivity desk, SensorManager sensors) {
        this.desk = desk;
        this.sensors = sensors;
    }

    boolean hasProximity() {
        return sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null;
    }

    void select(String screen, boolean allowGestures) {
        sensors.unregisterListener(this);
        handler.removeCallbacks(this);
        nearSince = 0;
        seenFar = false;
        lab = "lab".equals(screen);
        companion = "companion".equals(screen);
        gestures = allowGestures && (companion || "desk".equals(screen));
        Arrays.fill(values, Float.NaN);
        if (lab || companion || gestures) {
            if (!listen(Sensor.TYPE_PROXIMITY, SensorManager.SENSOR_DELAY_NORMAL) && gestures) {
                desk.emit("sensorError", "");
            }
        }
        if (lab || companion) {
            listen(Sensor.TYPE_LIGHT, SensorManager.SENSOR_DELAY_NORMAL);
            listen(Sensor.TYPE_ACCELEROMETER, 40000);
            if (lab) {
                listen(Sensor.TYPE_MAGNETIC_FIELD, 80000);
                listen(Sensor.TYPE_GYROSCOPE, 80000);
            }
            handler.postDelayed(this, 160);
        }
    }

    private boolean listen(int type, int rate) {
        Sensor sensor = sensors.getDefaultSensor(type);
        return sensor != null && sensors.registerListener(this, sensor, rate);
    }

    @Override public void run() {
        StringBuilder packet = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) packet.append(',');
            if (!Float.isNaN(values[i])) packet.append(values[i]);
        }
        desk.emit("sensors", packet.toString());
        values[11] = Float.NaN;
        handler.postDelayed(this, lab ? 125 : 240);
    }

    @Override public void onSensorChanged(SensorEvent event) {
        float[] axis = event.values;
        switch (event.sensor.getType()) {
            case Sensor.TYPE_LIGHT:
                values[0] = axis[0];
                break;
            case Sensor.TYPE_PROXIMITY:
                boolean near = axis[0] < Math.min(event.sensor.getMaximumRange(), 5f);
                values[1] = near ? 1 : 0;
                if (gestures) handleCover(near, event.timestamp);
                break;
            case Sensor.TYPE_ACCELEROMETER:
                if (!Float.isNaN(values[2])) {
                    float x = values[2] - axis[0];
                    float y = values[3] - axis[1];
                    float z = values[4] - axis[2];
                    float change = (float) Math.sqrt(x*x + y*y + z*z);
                    if (Float.isNaN(values[11]) || change > values[11]) values[11] = change;
                }
                System.arraycopy(axis, 0, values, 2, 3);
                break;
            case Sensor.TYPE_MAGNETIC_FIELD:
                System.arraycopy(axis, 0, values, 5, 3);
                break;
            case Sensor.TYPE_GYROSCOPE:
                System.arraycopy(axis, 0, values, 8, 3);
                break;
        }
    }

    private void handleCover(boolean near, long timestamp) {
        if (near) {
            if (seenFar && nearSince == 0) nearSince = timestamp;
        } else {
            seenFar = true;
            if (nearSince == 0) return;
            long durationMs = (timestamp - nearSince) / 1000000;
            nearSince = 0;
            if (durationMs >= 100 && durationMs <= 3500) desk.emit("cover", Long.toString(durationMs));
        }
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
