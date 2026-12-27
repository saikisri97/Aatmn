package local.jarvis.desk;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.SensorManager;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Vibrator;
import android.speech.RecognizerIntent;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.View;

import org.json.JSONObject;

import java.util.ArrayList;

public final class DeskActivity extends Activity {
    private static final String DASHBOARD = "file:///android_asset/Aatmn.html";
    private static final int SPEAK = 1;
    private static final String GESTURES = "gestures";
    private static final String CAMERA_GESTURES = "cameraGestures";
    private SharedPreferences settings;
    private WebView page;
    private DeskSensors sensors;
    private GestureCamera camera;
    private DeskCalendar calendar;
    private DeskWeather weather;
    private WirelessClipboard exchange;
    private DockRemote remote;
    private DeskUpdates updates;
    private String screen = "desk";
    private boolean ready, resumed;
    private boolean bedtime;
    private String pendingVoice;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        settings = getSharedPreferences(PowerReceiver.SETTINGS, MODE_PRIVATE);
        sensors = new DeskSensors(this, (SensorManager) getSystemService(SENSOR_SERVICE));
        camera = new GestureCamera(this);
        calendar = new DeskCalendar(this);
        weather = new DeskWeather(this);
        exchange = new WirelessClipboard(getApplicationContext());
        remote = new DockRemote(this);
        page = new WebView(this);
        page.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        page.setBackgroundColor(0xff081119);
        setContentView(page);

        // Only bundled pages and snapshots signed by this app's certificate may use the bridge.
        WebSettings web = page.getSettings();
        web.setBlockNetworkLoads(true);
        web.setAllowContentAccess(false);
        web.setAllowFileAccess(false);
        web.setAllowFileAccessFromFileURLs(false);
        web.setAllowUniversalAccessFromFileURLs(false);
        web.setJavaScriptEnabled(true);
        page.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return true;
            }
        });
        page.addJavascriptInterface(new DeskControls(), "Xperia");
        page.addJavascriptInterface(exchange, "Exchange");
        updates = new DeskUpdates(this, page);
        updates.open();
    }

    void loadDashboard(UpdateBundle bundle) {
        ready = false;
        camera.enable(false);
        exchange.setPage(bundle == null ? null : bundle.clipboard);
        if (bundle == null) page.loadUrl(DASHBOARD);
        else page.loadDataWithBaseURL(DASHBOARD, bundle.html, "text/html", "UTF-8", DASHBOARD);
    }

    void emit(String event, String value) {
        if (!ready) return;
        String data = JSONObject.quote(value).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        page.evaluateJavascript("window.deskEvent('" + event + "'," + data + ")", null);
    }

    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent event) {
            reportBattery(event);
        }
    };

    private void reportBattery(Intent event) {
        if (event == null) return;
        boolean plugged = event.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        page.setKeepScreenOn(plugged && !bedtime);
        int level = event.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = event.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
        int status = event.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        String label = !plugged ? "Battery" :
                status == BatteryManager.BATTERY_STATUS_CHARGING ? "Charging" :
                status == BatteryManager.BATTERY_STATUS_FULL ? "Full" : "Plugged in";
        if (event.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
            emit("temperature", Float.toString(event.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f));
        }
        if (level >= 0 && scale > 0) emit("power", label + "|" + Math.round(100f * level / scale));
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        exchange.setForeground(true);
        remote.setForeground(true);
        page.onResume();
        updates.resume();
        if (ready) calendar.foreground(true);
        weather.foreground(true);
        updateCamera();
        registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        updateSensor();
    }

    @Override protected void onPause() {
        resumed = false;
        calendar.foreground(false);
        weather.foreground(false);
        camera.enable(false);
        updates.pause();
        exchange.setForeground(false);
        remote.setForeground(false);
        updateSensor();
        unregisterReceiver(battery);
        page.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        ready = false;
        camera.close();
        calendar.close();
        weather.close();
        remote.stop();
        updates.close();
        page.removeJavascriptInterface("Xperia");
        page.removeJavascriptInterface("Exchange");
        page.destroy();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (!ready) {
            super.onBackPressed();
            return;
        }
        page.evaluateJavascript("window.closeDeskPanel()", new ValueCallback<String>() {
            public void onReceiveValue(String result) {
                if (!"true".equals(result)) moveTaskToBack(true);
            }
        });
    }

    private void updateSensor() {
        sensors.select(resumed ? screen : "", settings.getBoolean(GESTURES, false));
    }

    private void updateCamera() {
        camera.enable(ready && resumed && settings.getBoolean(CAMERA_GESTURES, false));
    }

    private Intent speechRequest() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a command or a note")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != SPEAK) return;
        ArrayList<String> matches = result == RESULT_OK && data != null
                ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
        pendingVoice = matches == null || matches.isEmpty() ? "" : matches.get(0);
        deliverSpeech();
    }

    private void deliverSpeech() {
        if (ready && pendingVoice != null) {
            emit("speech", pendingVoice);
            pendingVoice = null;
        }
    }

    public final class DeskControls {
        @JavascriptInterface public void dashboardReady() {
            runOnUiThread(() -> {
                if (isDestroyed() || ready) return;
                ready = true;
                updateCamera();
                page.clearHistory();
                updates.loaded();
                calendar.foreground(resumed);
                weather.foreground(resumed);
                deliverSpeech();
                reportBattery(registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
                calendar.deliver();
            });
        }
        @JavascriptInterface public void checkUpdates() {
            runOnUiThread(() -> updates.check(true));
        }
        @JavascriptInterface public String startRemote() { return remote.start(); }
        @JavascriptInterface public String remoteStatus() { return remote.status(); }
        @JavascriptInterface public void stopRemote() { remote.stop(); }
        @JavascriptInterface public void fetchVocabulary() {
            runOnUiThread(() -> updates.fetchVocabulary());
        }
        @JavascriptInterface public String readVocabulary() {
            return settings.getString("german-vocabulary", "");
        }
        @JavascriptInterface public void saveVocabulary(String payload) {
            if (payload.length() <= 128 * 1024) {
                settings.edit().putString("german-vocabulary", payload).apply();
            }
        }
        @JavascriptInterface public void refreshCalendar() {
            calendar.refreshNow();
        }
        @JavascriptInterface public void openCalendarAccounts() {
            runOnUiThread(() -> {
                try { startActivity(new Intent(android.provider.Settings.ACTION_SYNC_SETTINGS)); }
                catch (ActivityNotFoundException error) {
                    startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                }
            });
        }
        @JavascriptInterface public void refreshWeather() { runOnUiThread(() -> weather.refreshNow()); }
        @JavascriptInterface public void locateWeather() {
            runOnUiThread(() -> weather.locate());
        }
        @JavascriptInterface public void setBedtime(boolean sleeping) {
            runOnUiThread(() -> {
                bedtime = sleeping;
                Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                reportBattery(battery);
            });
        }
        @JavascriptInterface public void installUpdate() {
            runOnUiThread(() -> updates.install());
        }
        @JavascriptInterface public String readState() {
            return settings.getString("state", "");
        }
        @JavascriptInterface public boolean saveState(String json) {
            return settings.edit().putString("state", json).commit();
        }
        @JavascriptInterface public boolean openOnPower() {
            return settings.getBoolean(PowerReceiver.AUTO_OPEN, false);
        }
        @JavascriptInterface public void setOpenOnPower(boolean enable) {
            settings.edit().putBoolean(PowerReceiver.AUTO_OPEN, enable).apply();
        }
        @JavascriptInterface public boolean hasProximity() {
            return sensors.hasProximity();
        }
        @JavascriptInterface public void selectScreen(final String name) {
            runOnUiThread(new Runnable() {
                public void run() {
                    screen = name;
                    updateSensor();
                }
            });
        }
        @JavascriptInterface public boolean gestures() {
            return settings.getBoolean(GESTURES, false);
        }
        @JavascriptInterface public boolean cameraGestures() {
            return settings.getBoolean(CAMERA_GESTURES, false);
        }
        @JavascriptInterface public void setHandInput(String input) {
            if (!"camera".equals(input) && !"proximity".equals(input) && !"off".equals(input)) return;
            settings.edit().putBoolean(CAMERA_GESTURES, "camera".equals(input))
                    .putBoolean(GESTURES, "proximity".equals(input)).apply();
            runOnUiThread(() -> {
                updateSensor();
                updateCamera();
            });
        }
        @JavascriptInterface public void setGestures(boolean enable) {
            settings.edit().putBoolean(GESTURES, enable).apply();
            runOnUiThread(new Runnable() {
                public void run() { updateSensor(); }
            });
        }
        @JavascriptInterface public void pulse() {
            Vibrator motor = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (motor != null && motor.hasVibrator()) motor.vibrate(300);
        }
        @JavascriptInterface public boolean hasVoice() {
            return speechRequest().resolveActivity(getPackageManager()) != null;
        }
        @JavascriptInterface public void listen() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        startActivityForResult(speechRequest(), SPEAK);
                    } catch (ActivityNotFoundException | SecurityException error) {
                        emit("speech", "");
                    }
                }
            });
        }
    }
}
