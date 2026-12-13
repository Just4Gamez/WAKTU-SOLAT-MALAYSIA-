package io.github.just4gamez.waktusolat;

import android.app.AlarmManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Penggera azan apps sendiri: apps memainkan azan sendiri pada kuat bunyi
 * yang dipilih, dan penggera dipasang sebagai penggera jam supaya tepat.
 */
@CapacitorPlugin(name = "AzanPenggera")
public class AzanPenggeraPlugin extends Plugin {

    @PluginMethod
    public void schedule(PluginCall call) {
        Context c = getContext();
        JSArray alarms = call.getArray("alarms");
        JSONArray clean = new JSONArray();
        if (alarms != null) {
            for (int i = 0; i < alarms.length(); i++) {
                JSONObject a = alarms.optJSONObject(i);
                if (a == null || a.optLong("at", 0) <= 0) continue;
                clean.put(a);
            }
        }
        AzanStore.saveSettings(c, call.getInt("volume", 80), Boolean.TRUE.equals(call.getBoolean("lepasSenyap", true)));
        AzanStore.saveAlarms(c, clean);
        AzanService.ensureChannels(c);
        long next = AzanStore.scheduleNext(c);
        JSObject res = new JSObject();
        res.put("count", clean.length());
        res.put("nextAt", next);
        call.resolve(res);
    }

    /** Tambah satu penggera (contohnya Uji Alarm 10 saat) tanpa buang yang lain. */
    @PluginMethod
    public void addAlarm(PluginCall call) {
        Context c = getContext();
        JSObject alarm = call.getObject("alarm");
        if (alarm == null || alarm.optLong("at", 0) <= 0) {
            call.reject("alarm.at diperlukan");
            return;
        }
        JSONArray list = AzanStore.alarms(c);
        JSONArray out = new JSONArray();
        long id = alarm.optLong("id", -1);
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.optJSONObject(i);
            if (a != null && a.optLong("id", -2) != id) out.put(a);
        }
        out.put(alarm);
        AzanStore.saveAlarms(c, out);
        AzanService.ensureChannels(c);
        long next = AzanStore.scheduleNext(c);
        JSObject res = new JSObject();
        res.put("nextAt", next);
        call.resolve(res);
    }

    @PluginMethod
    public void setSettings(PluginCall call) {
        Context c = getContext();
        AzanStore.saveSettings(c, call.getInt("volume", AzanStore.volume(c)),
            Boolean.TRUE.equals(call.getBoolean("lepasSenyap", AzanStore.lepasSenyap(c))));
        call.resolve();
    }

    @PluginMethod
    public void cancelAll(PluginCall call) {
        AzanStore.cancelAll(getContext());
        call.resolve();
    }

    @PluginMethod
    public void preview(PluginCall call) {
        String sound = call.getString("sound", "azan");
        int volume = call.getInt("volume", AzanStore.volume(getContext()));
        try {
            AzanService.startPreview(getContext(), sound, volume);
            call.resolve();
        } catch (RuntimeException e) {
            call.reject("Tidak dapat memainkan bunyi");
        }
    }

    @PluginMethod
    public void stop(PluginCall call) {
        AzanService.stopNow(getContext());
        call.resolve();
    }

    @PluginMethod
    public void getState(PluginCall call) {
        Context c = getContext();
        JSObject res = new JSObject();
        res.put("count", AzanStore.countUpcoming(c));
        JSONObject next = AzanStore.nextAlarm(c, System.currentTimeMillis());
        res.put("nextAt", next == null ? 0 : next.optLong("at"));
        res.put("playing", AzanService.playing);
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        res.put("batteryRestricted", pm != null && !pm.isIgnoringBatteryOptimizations(c.getPackageName()));
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        res.put("exact", Build.VERSION.SDK_INT < Build.VERSION_CODES.S || (am != null && am.canScheduleExactAlarms()));
        call.resolve(res);
    }

    /** Buka soalan sistem supaya apps tidak dihadkan oleh penjimat bateri. */
    @PluginMethod
    public void openBatterySetting(PluginCall call) {
        Context c = getContext();
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            try {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (RuntimeException ignored) {
            }
        }
        call.resolve();
    }
}
