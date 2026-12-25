package local.jarvis.desk;

import android.content.ContentUris;
import android.content.Context;
import android.content.ContentResolver;
import android.content.SyncAdapterType;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.os.Handler;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reads the calendars already synced on the device. Never stores event details. */
final class DeskCalendar {
    private final DeskActivity desk;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler();
    private boolean foreground;
    private long checked;
    private String latest;

    DeskCalendar(DeskActivity desk) { this.desk = desk; }

    void foreground(boolean active) {
        foreground = active;
        if (active) deliver();
        if (active) refresh();
    }

    void deliver() {
        if (foreground && latest != null) desk.emit("calendar", latest);
    }

    void refresh() {
        if (!foreground || System.currentTimeMillis() - checked < 60000) return;
        checked = System.currentTimeMillis();
        worker.execute(() -> {
            String result = read();
            ui.post(() -> {
                latest = result;
                if (foreground) desk.emit("calendar", result);
            });
        });
    }

    void refreshNow() {
        ui.post(() -> {
            checked = 0;
            refresh();
        });
    }

    private String read() {
        JSONArray events = new JSONArray();
        try {
            int calendars=0, google=0;
            try (Cursor rows=desk.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars.ACCOUNT_TYPE},null,null,null)) {
                if(rows!=null) while(rows.moveToNext()) {
                    calendars++;
                    if("com.google".equals(rows.getString(0))) google++;
                }
            }
            boolean googleSync=false;
            for(SyncAdapterType adapter:ContentResolver.getSyncAdapterTypes()) {
                if("com.android.calendar".equals(adapter.authority) &&
                        "com.google".equals(adapter.accountType)) googleSync=true;
            }
            Calendar day = Calendar.getInstance();
            day.set(Calendar.HOUR_OF_DAY, 0);
            day.set(Calendar.MINUTE, 0);
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);
            long start = day.getTimeInMillis();
            day.add(Calendar.DAY_OF_MONTH, 1);
            long end = day.getTimeInMillis();
            Uri.Builder uri = CalendarContract.Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(uri, start);
            ContentUris.appendId(uri, end);
            String[] columns = {CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY};
            try (Cursor rows = desk.getContentResolver().query(uri.build(), columns, null, null,
                    CalendarContract.Instances.BEGIN + " ASC")) {
                if (rows != null) {
                    while (rows.moveToNext() && events.length() < 30) {
                        JSONObject event = new JSONObject();
                        event.put("title", rows.getString(0));
                        event.put("begin", rows.getLong(1));
                        event.put("end", rows.getLong(2));
                        event.put("allDay", rows.getInt(3) != 0);
                        events.put(event);
                    }
                }
            }
            return new JSONObject().put("events", events).put("calendars",calendars)
                    .put("googleCalendars",google).put("googleSyncAvailable",googleSync)
                    .put("checked",System.currentTimeMillis()).toString();
        } catch (SecurityException denied) {
            return "{\"error\":\"Calendar access denied\"}";
        } catch (Exception unavailable) {
            return "{\"error\":\"Calendar unavailable\"}";
        }
    }

    void close() {
        foreground = false;
        latest = null;
        worker.shutdownNow();
    }
}
