package local.jarvis.desk;

import android.os.Handler;
import android.os.Bundle;
import android.os.Looper;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Forecasts for three Indian places and the phone's approximate current area. */
final class DeskWeather {
    private final DeskActivity desk;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler();
    private boolean foreground;
    private long checked;
    private String latest;
    private Location location;
    private String locationStatus="Waiting for phone location";
    private boolean locating, busy;
    private final LocationListener listener=new LocationListener() {
        public void onLocationChanged(Location value) {
            if(value==null) return;
            location=value;
            locationStatus="Current area";
            stopLocation();
            checked=0;
            refresh();
        }
        public void onStatusChanged(String provider,int status,Bundle extras) {}
        public void onProviderEnabled(String provider) {}
        public void onProviderDisabled(String provider) {}
    };
    private LocationManager manager() {
        return (LocationManager)desk.getSystemService(Context.LOCATION_SERVICE);
    }
    void locate() {
        if(!foreground || locating) return;
        if(location!=null && System.currentTimeMillis()-location.getTime()>60*60000) location=null;
        try {
            LocationManager manager=manager();
            if(manager==null || !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationStatus="Enable Android Location · network location";
                checked=0; refresh(); return;
            }
            Location last=manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if(last!=null && System.currentTimeMillis()-last.getTime()<60*60000) location=last;
            locating=true;
            manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER,listener,Looper.getMainLooper());
            ui.postDelayed(locationTimeout,20000);
        } catch(SecurityException denied) {
            stopLocation();
            locationStatus="Location permission unavailable";
            checked=0; refresh();
        } catch(RuntimeException missing) {
            stopLocation();
            locationStatus="Network location unavailable on this phone";
            checked=0; refresh();
        }
    }
    private final Runnable locationTimeout=() -> {
        stopLocation();
        if(location==null) locationStatus="No location fix · enable Android Location";
        checked=0; refresh();
    };
    private void stopLocation() {
        ui.removeCallbacks(locationTimeout);
        if(locating) {
            try { manager().removeUpdates(listener); } catch(RuntimeException ignored) {}
        }
        locating=false;
    }
    private final Runnable poll=new Runnable() {
        public void run() {
            if(!foreground) return;
            locate();
            refresh();
            ui.postDelayed(this,30*60000);
        }
    };
    DeskWeather(DeskActivity desk) { this.desk = desk; }
    void foreground(boolean active) {
        foreground = active;
        ui.removeCallbacks(poll);
        if(!active) stopLocation();
        if (active && latest != null) desk.emit("weather", latest);
        if (active) poll.run();
    }
    void refresh() {
        if (!foreground || busy || System.currentTimeMillis()-checked < 30*60000) return;
        busy=true;
        checked=System.currentTimeMillis();
        final Location local=location;
        final String areaStatus=locationStatus;
        worker.execute(() -> {
            JSONArray places=new JSONArray();
            String[] names={"Uppal","Nallagandla","Paramkudi","Current area"};
            double[] lat={17.40181,17.47748,9.5494,local==null?0:local.getLatitude()},
                    lon={78.560188,78.3103,78.5891,local==null?0:local.getLongitude()};
            for(int i=0;i<names.length;i++) {
                if(i==3 && local==null) continue;
                try {
                    URL url=new URL("https://api.open-meteo.com/v1/forecast?latitude="+lat[i]+
                            "&longitude="+lon[i]+"&current=temperature_2m,weather_code");
                    HttpsURLConnection http=(HttpsURLConnection)url.openConnection();
                    http.setConnectTimeout(8000);
                    http.setReadTimeout(8000);
                    http.setInstanceFollowRedirects(false);
                    try {
                        if(http.getResponseCode()!=HttpURLConnection.HTTP_OK) continue;
                        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                        try(InputStream input=http.getInputStream()) {
                            byte[] buffer=new byte[2048];
                            int size;
                            while((size=input.read(buffer))!=-1 && bytes.size()<8192) bytes.write(buffer,0,size);
                        }
                        JSONObject current=new JSONObject(bytes.toString("UTF-8")).getJSONObject("current");
                        places.put(new JSONObject().put("name",names[i])
                                .put("temperature",current.getDouble("temperature_2m"))
                                .put("code",current.getInt("weather_code")).put("local",i==3));
                    } finally { http.disconnect(); }
                } catch(Exception ignored) {}
            }
            String result;
            try {
                result=new JSONObject().put("places",places)
                        .put("checked",System.currentTimeMillis()).put("locationStatus",areaStatus).toString();
            } catch(Exception error) { result="{\"places\":[]}"; }
            final String payload=result;
            ui.post(() -> {
                busy=false;
                latest=payload;
                if(foreground) desk.emit("weather",payload);
                if(local==null && location!=null) { checked=0; refresh(); }
            });
        });
    }
    void close() { foreground=false; ui.removeCallbacks(poll); stopLocation(); worker.shutdownNow(); }
}
