package io.github.just4gamez.waktusolat;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Simpan senarai waktu azan dan tetapan bunyi, dan pasang penggera untuk waktu
 * yang seterusnya. Hanya satu penggera dipasang pada satu masa; selepas ia
 * berbunyi, penggera seterusnya dipasang.
 */
final class AzanStore {

    static final String PREFS = "azan_penggera";
    static final String ACTION_FIRE = "io.github.just4gamez.waktusolat.AZAN_MASUK";
    private static final int REQ_FIRE = 7001;
    private static final int REQ_SHOW = 7002;

    private AzanStore() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static JSONArray alarms(Context c) {
        try {
            return new JSONArray(prefs(c).getString("alarms", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static void saveAlarms(Context c, JSONArray list) {
        prefs(c).edit().putString("alarms", list.toString()).apply();
    }

    /** Kuat bunyi 0-100, atau -1 untuk ikut kelantangan penggera telefon. */
    static int volume(Context c) {
        return prefs(c).getInt("volume", 80);
    }

    static boolean lepasSenyap(Context c) {
        return prefs(c).getBoolean("lepasSenyap", true);
    }

    static void saveSettings(Context c, int volume, boolean lepasSenyap) {
        prefs(c).edit().putInt("volume", volume).putBoolean("lepasSenyap", lepasSenyap).apply();
    }

    /** Waktu terawal yang masih akan datang (selepas 'after'), atau null. */
    static JSONObject nextAlarm(Context c, long after) {
        JSONArray list = alarms(c);
        JSONObject best = null;
        long bestAt = Long.MAX_VALUE;
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.optJSONObject(i);
            if (a == null) continue;
            long at = a.optLong("at", 0);
            if (at > after && at < bestAt) {
                best = a;
                bestAt = at;
            }
        }
        return best;
    }

    static int countUpcoming(Context c) {
        JSONArray list = alarms(c);
        long now = System.currentTimeMillis();
        int n = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.optJSONObject(i);
            if (a != null && a.optLong("at", 0) > now) n++;
        }
        return n;
    }

    private static PendingIntent firePendingIntent(Context c) {
        Intent i = new Intent(c, AzanAlarmReceiver.class);
        i.setAction(ACTION_FIRE);
        return PendingIntent.getBroadcast(c, REQ_FIRE, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Pasang penggera untuk waktu seterusnya. Pulangkan masa penggera (0 jika tiada). */
    static long scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent fire = firePendingIntent(c);
        JSONObject next = nextAlarm(c, System.currentTimeMillis() + 1000);
        if (am == null) return 0;
        if (next == null) {
            am.cancel(fire);
            prefs(c).edit().remove("armed").apply();
            return 0;
        }
        long at = next.optLong("at");
        prefs(c).edit().putString("armed", next.toString()).apply();

        Intent show = new Intent(c, MainActivity.class);
        show.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent showPi = PendingIntent.getActivity(c, REQ_SHOW, show, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms();
            if (exact) {
                // Penggera jam: paling boleh dipercayai, tidak ditangguhkan oleh mod jimat bateri.
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, showPi), fire);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire);
        }
        return at;
    }

    static void cancelAll(Context c) {
        saveAlarms(c, new JSONArray());
        scheduleNext(c);
    }
}
