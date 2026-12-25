package local.jarvis.desk;

import android.os.Handler;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Small, read-only forecast for three fixed places. */
final class DeskWeather {
    private final DeskActivity desk;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler();
    private boolean foreground;
    private long checked;
    private String latest;
    DeskWeather(DeskActivity desk) { this.desk = desk; }
    void foreground(boolean active) {
        foreground = active;
        if (active && latest != null) desk.emit("weather", latest);
        if (active) refresh();
    }
    void refresh() {
        if (!foreground || System.currentTimeMillis()-checked < 30*60000) return;
        checked=System.currentTimeMillis();
        worker.execute(() -> {
            JSONArray places=new JSONArray();
            String[] names={"Uppal","Nallagandla","Paramkudi"};
            double[] lat={17.40181,17.47748,9.5494}, lon={78.560188,78.3103,78.5891};
            for(int i=0;i<names.length;i++) {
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
                                .put("code",current.getInt("weather_code")));
                    } finally { http.disconnect(); }
                } catch(Exception ignored) {}
            }
            String result;
            try {
                result=new JSONObject().put("places",places)
                        .put("checked",System.currentTimeMillis()).toString();
            } catch(Exception error) { result="{\"places\":[]}"; }
            final String payload=result;
            ui.post(() -> {
                latest=payload;
                if(foreground) desk.emit("weather",payload);
            });
        });
    }
    void close() { foreground=false; worker.shutdownNow(); }
}
