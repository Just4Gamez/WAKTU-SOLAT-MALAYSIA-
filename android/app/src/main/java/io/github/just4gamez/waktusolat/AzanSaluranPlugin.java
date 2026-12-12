package io.github.just4gamez.waktusolat;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.net.Uri;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Saluran notifikasi azan yang memainkan bunyi melalui aliran PENGGERA (alarm),
 * bukan aliran notifikasi. Dengan cara ini azan tetap berbunyi walaupun telefon
 * dalam mod senyap atau getar, dan Android menganggapnya sebagai penggera dalam
 * mod Jangan Ganggu (dibenarkan selagi pengguna tidak menyekat penggera).
 */
@CapacitorPlugin(name = "AzanSaluran")
public class AzanSaluranPlugin extends Plugin {

    @PluginMethod
    public void createAlarmChannel(PluginCall call) {
        String id = call.getString("id");
        String name = call.getString("name");
        if (id == null || name == null) {
            call.reject("id dan name diperlukan");
            return;
        }
        int importance = call.getInt("importance", NotificationManager.IMPORTANCE_HIGH);
        NotificationChannel channel = new NotificationChannel(id, name, importance);
        channel.setDescription(call.getString("description", ""));
        channel.setLockscreenVisibility(call.getInt("visibility", 1));
        channel.enableVibration(Boolean.TRUE.equals(call.getBoolean("vibration", true)));
        channel.enableLights(false);

        String sound = call.getString("sound", null);
        if (sound != null && !sound.isEmpty()) {
            if (sound.contains(".")) {
                sound = sound.substring(0, sound.lastIndexOf('.'));
            }
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build();
            Uri uri = Uri.parse(ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + getContext().getPackageName() + "/raw/" + sound);
            channel.setSound(uri, attrs);
        }

        NotificationManager nm = (NotificationManager) getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(channel);
        call.resolve();
    }

    /** Maklumat ringkas supaya apps boleh beri amaran jika azan mungkin tidak kedengaran. */
    @PluginMethod
    public void getSoundState(PluginCall call) {
        JSObject res = new JSObject();
        AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
        NotificationManager nm = (NotificationManager) getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        if (am != null) {
            res.put("alarmVolume", am.getStreamVolume(AudioManager.STREAM_ALARM));
            res.put("alarmVolumeMax", am.getStreamMaxVolume(AudioManager.STREAM_ALARM));
            res.put("ringerMode", am.getRingerMode());
        }
        if (nm != null) {
            res.put("interruptionFilter", nm.getCurrentInterruptionFilter());
        }
        call.resolve(res);
    }
}
