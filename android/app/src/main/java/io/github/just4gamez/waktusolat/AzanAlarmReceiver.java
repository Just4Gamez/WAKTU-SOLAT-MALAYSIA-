package io.github.just4gamez.waktusolat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Menerima penggera waktu solat dan memulakan azan. Juga memasang semula
 * penggera selepas telefon dihidupkan semula, apps dikemas kini, atau jam
 * telefon ditukar.
 */
public class AzanAlarmReceiver extends BroadcastReceiver {

    /** Abaikan penggera yang terlalu lewat (contohnya telefon tertutup ketika waktu masuk). */
    private static final long MAX_LEWAT_MS = 20 * 60 * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (AzanStore.ACTION_FIRE.equals(action)) {
            String armed = AzanStore.prefs(context).getString("armed", null);
            AzanStore.prefs(context).edit().remove("armed").apply();
            // Pasang waktu seterusnya dahulu supaya jadual tidak terputus.
            AzanStore.scheduleNext(context);
            if (armed == null) return;
            try {
                JSONObject alarm = new JSONObject(armed);
                long late = System.currentTimeMillis() - alarm.optLong("at", 0);
                if (late > MAX_LEWAT_MS) return;
                AzanService.startForAlarm(context, alarm);
            } catch (JSONException ignored) {
            }
            return;
        }
        // BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED
        AzanStore.scheduleNext(context);
    }
}
