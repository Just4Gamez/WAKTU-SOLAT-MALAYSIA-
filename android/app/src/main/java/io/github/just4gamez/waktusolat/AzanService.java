package io.github.just4gamez.waktusolat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import androidx.core.app.NotificationCompat;
import org.json.JSONObject;

/**
 * Mainkan azan atau bunyi biasa sendiri (bukan sebagai bunyi notifikasi), supaya:
 *  - azan dimainkan sampai habis walaupun notifikasi disentuh atau ditolak,
 *  - kuat bunyi boleh ditetapkan dalam apps,
 *  - ada butang Hentikan.
 */
public class AzanService extends Service implements MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {

    static final String ACTION_PLAY = "io.github.just4gamez.waktusolat.MAIN_AZAN";
    static final String ACTION_STOP = "io.github.just4gamez.waktusolat.HENTI_AZAN";

    static final String CH_MAIN = "azan_sedang_main_v1";
    static final String CH_MASUK = "waktu_masuk_v1";
    private static final int NOTIF_MAIN = 4242;
    private static final long PREVIEW_MS = 10_000L;
    private static final long MAX_MS = 6 * 60 * 1000L;

    static volatile boolean playing = false;

    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focusRequest;
    private int restoreVolume = -1;
    private boolean preview = false;
    private String doneTitle;
    private String doneBody;
    private int doneId;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stopper = () -> finish(true);

    /** Dipanggil oleh penerima penggera apabila masuk waktu. */
    static void startForAlarm(Context c, JSONObject alarm) {
        String sound = alarm.optString("sound", "azan");
        String title = alarm.optString("title", "Masuk Waktu Solat");
        String body = alarm.optString("body", "");
        int id = (int) (alarm.optLong("id", 1) % Integer.MAX_VALUE);
        if ("senyap".equals(sound)) {
            postMasuk(c, id, title, body);
            return;
        }
        Intent i = new Intent(c, AzanService.class);
        i.setAction(ACTION_PLAY);
        i.putExtra("sound", sound);
        i.putExtra("title", title);
        i.putExtra("body", body);
        i.putExtra("id", id);
        i.putExtra("volume", AzanStore.volume(c));
        i.putExtra("lepasSenyap", AzanStore.lepasSenyap(c));
        i.putExtra("preview", false);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                c.startForegroundService(i);
            } else {
                c.startService(i);
            }
        } catch (RuntimeException e) {
            // Telefon tidak benarkan servis dimulakan: guna notifikasi berbunyi sebagai ganti.
            postFallback(c, id, title, body, sound, AzanStore.lepasSenyap(c));
        }
    }

    /** Cuba bunyi sekarang (10 saat) dengan kuat bunyi yang dipilih. */
    static void startPreview(Context c, String sound, int volume) {
        Intent i = new Intent(c, AzanService.class);
        i.setAction(ACTION_PLAY);
        i.putExtra("sound", sound);
        i.putExtra("title", "Cuba bunyi azan");
        i.putExtra("body", "Beginilah kuatnya bunyi apabila masuk waktu.");
        i.putExtra("id", 2);
        i.putExtra("volume", volume);
        i.putExtra("lepasSenyap", true);
        i.putExtra("preview", true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    static void stopNow(Context c) {
        Intent i = new Intent(c, AzanService.class);
        i.setAction(ACTION_STOP);
        try {
            c.startService(i);
        } catch (RuntimeException ignored) {
        }
    }

    static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel main = new NotificationChannel(CH_MAIN, "Azan sedang dimainkan", NotificationManager.IMPORTANCE_HIGH);
        main.setDescription("Notifikasi dengan butang Hentikan semasa azan dimainkan");
        main.setSound(null, null);
        main.enableVibration(false);
        main.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(main);
        NotificationChannel masuk = new NotificationChannel(CH_MASUK, "Masuk waktu solat", NotificationManager.IMPORTANCE_DEFAULT);
        masuk.setDescription("Peringatan masuk waktu (bunyi dimainkan oleh apps)");
        masuk.setSound(null, null);
        masuk.enableVibration(false);
        nm.createNotificationChannel(masuk);
    }

    private static PendingIntent openAppIntent(Context c) {
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 7101, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Notifikasi biasa (tanpa bunyi) bahawa waktu telah masuk. */
    static void postMasuk(Context c, int id, String title, String body) {
        ensureChannels(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Notification n = new NotificationCompat.Builder(c, CH_MASUK)
            .setSmallIcon(R.drawable.ic_stat_azan)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent(c))
            .build();
        try {
            nm.notify(id, n);
        } catch (SecurityException ignored) {
        }
    }

    /** Jika servis tidak boleh dimulakan: notifikasi pada saluran yang ada bunyi azan. */
    static void postFallback(Context c, int id, String title, String body, String sound, boolean lepas) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String ch;
        if ("notifikasi".equals(sound)) ch = lepas ? "biasa_penggera_v1" : "bunyi_biasa_v1";
        else ch = lepas ? "azan_penggera_v1" : "azan_penuh_v2";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(ch) == null) ch = CH_MASUK;
        ensureChannels(c);
        Notification n = new NotificationCompat.Builder(c, ch)
            .setSmallIcon(R.drawable.ic_stat_azan)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent(c))
            .build();
        try {
            nm.notify(id, n);
        } catch (SecurityException ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            if (player == null && !playing) {
                stopSelf();
                return START_NOT_STICKY;
            }
            finish(true);
            return START_NOT_STICKY;
        }

        // Azan baru menggantikan yang sedang dimainkan
        releasePlayer();

        String sound = intent.getStringExtra("sound");
        if (sound == null) sound = "azan";
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        int volume = intent.getIntExtra("volume", 80);
        boolean lepas = intent.getBooleanExtra("lepasSenyap", true);
        preview = intent.getBooleanExtra("preview", false);
        doneTitle = title;
        doneBody = body;
        doneId = intent.getIntExtra("id", 1);

        ensureChannels(this);
        Intent stopIntent = new Intent(this, AzanService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 7102, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, CH_MAIN)
            .setSmallIcon(R.drawable.ic_stat_azan)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent(this))
            .setDeleteIntent(stopPi)
            .addAction(0, "Hentikan", stopPi)
            .build();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_MAIN, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_MAIN, n);
            }
        } catch (RuntimeException e) {
            if (!preview) postFallback(this, doneId, title, body, sound, lepas);
            stopSelf();
            return START_NOT_STICKY;
        }
        playing = true;

        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        boolean modSenyap = audio != null && audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
        boolean janganGanggu = nm != null && nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
        if (!preview && !lepas && (modSenyap || janganGanggu)) {
            // Pengguna mahu bunyi ikut mod senyap telefon: getar sahaja jika mod getar.
            if (audio != null && audio.getRingerMode() == AudioManager.RINGER_MODE_VIBRATE) vibrateOnce();
            finish(true);
            return START_NOT_STICKY;
        }

        try {
            if (audio != null && volume >= 0) {
                int max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                int target = Math.max(1, Math.round(max * Math.min(100, volume) / 100f));
                restoreVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM);
                audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0);
            }
        } catch (RuntimeException e) {
            restoreVolume = -1;
        }

        AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
        if (audio != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .build();
            try {
                audio.requestAudioFocus(focusRequest);
            } catch (RuntimeException ignored) {
            }
        }

        String raw = "notifikasi".equals(sound) ? "notifikasi" : ("azan_subuh".equals(sound) ? "azan_subuh" : "azan");
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(attrs);
            player.setDataSource(this, Uri.parse("android.resource://" + getPackageName() + "/raw/" + raw));
            player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            player.setOnCompletionListener(this);
            player.setOnErrorListener(this);
            player.prepare();
            player.start();
        } catch (Exception e) {
            if (!preview) postFallback(this, doneId, title, body, sound, lepas);
            finish(false);
            return START_NOT_STICKY;
        }
        handler.postDelayed(stopper, preview ? PREVIEW_MS : MAX_MS);
        return START_NOT_STICKY;
    }

    private void vibrateOnce() {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(new long[] {0, 600, 300, 600}, -1));
            } else {
                v.vibrate(new long[] {0, 600, 300, 600}, -1);
            }
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        finish(true);
    }

    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        finish(true);
        return true;
    }

    private void releasePlayer() {
        handler.removeCallbacks(stopper);
        if (player != null) {
            try {
                player.stop();
            } catch (RuntimeException ignored) {
            }
            player.release();
            player = null;
        }
        if (audio != null && restoreVolume >= 0) {
            try {
                audio.setStreamVolume(AudioManager.STREAM_ALARM, restoreVolume, 0);
            } catch (RuntimeException ignored) {
            }
        }
        restoreVolume = -1;
        if (audio != null && focusRequest != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                audio.abandonAudioFocusRequest(focusRequest);
            } catch (RuntimeException ignored) {
            }
        }
        focusRequest = null;
    }

    private void finish(boolean showMasuk) {
        releasePlayer();
        playing = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        if (showMasuk && !preview && doneTitle != null) {
            postMasuk(this, doneId, doneTitle, doneBody);
        }
        doneTitle = null;
        stopSelf();
    }

    @Override
    public void onDestroy() {
        releasePlayer();
        playing = false;
        super.onDestroy();
    }
}
