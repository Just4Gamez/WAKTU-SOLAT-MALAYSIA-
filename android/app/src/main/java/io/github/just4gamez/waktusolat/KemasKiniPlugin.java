package io.github.just4gamez.waktusolat;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/**
 * Semak versi baru apps di GitHub Releases dan pasang terus dari dalam apps.
 */
@CapacitorPlugin(name = "KemasKini")
public class KemasKiniPlugin extends Plugin {

    private static final String BASE = "https://github.com/Just4Gamez/WAKTU-SOLAT-MALAYSIA-/releases/download/apk-terkini/";
    private static final String VERSION_URL = BASE + "versi.json";
    private static final String APK_URL = BASE + "waktu-solat.apk";

    private long currentVersion() {
        try {
            Context c = getContext();
            PackageInfo info = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return info.getLongVersionCode();
            return info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url + (url.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis()).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Cache-Control", "no-cache");
        return conn;
    }

    @PluginMethod
    public void check(PluginCall call) {
        new Thread(() -> {
            JSObject res = new JSObject();
            long current = currentVersion();
            res.put("current", current);
            try {
                HttpURLConnection conn = open(VERSION_URL);
                int code = conn.getResponseCode();
                if (code != 200) {
                    call.reject("Gagal semak versi (" + code + ")");
                    return;
                }
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try (InputStream in = conn.getInputStream()) {
                    byte[] b = new byte[4096];
                    int n;
                    while ((n = in.read(b)) > 0 && buf.size() < 65536) buf.write(b, 0, n);
                }
                JSONObject v = new JSONObject(new String(buf.toByteArray(), StandardCharsets.UTF_8));
                long latest = v.optLong("versionCode", 0);
                res.put("latest", latest);
                res.put("available", latest > current);
                call.resolve(res);
            } catch (Exception e) {
                call.reject("Gagal semak versi");
            }
        }).start();
    }

    @PluginMethod
    public void install(PluginCall call) {
        Context c = getContext();
        boolean openPermission = Boolean.TRUE.equals(call.getBoolean("openPermissionSetting", true));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !c.getPackageManager().canRequestPackageInstalls()) {
            if (openPermission) {
                try {
                    Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                } catch (RuntimeException ignored) {
                }
            }
            JSObject res = new JSObject();
            res.put("needPermission", true);
            call.resolve(res);
            return;
        }
        new Thread(() -> {
            File apk = new File(c.getCacheDir(), "kemaskini.apk");
            try {
                HttpURLConnection conn = open(APK_URL);
                if (conn.getResponseCode() != 200) {
                    call.reject("Gagal muat turun");
                    return;
                }
                try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                    byte[] b = new byte[65536];
                    int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                }
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(c.getPackageName());
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                }
                int sessionId = pi.createSession(params);
                try (PackageInstaller.Session session = pi.openSession(sessionId)) {
                    try (OutputStream out = session.openWrite("waktu-solat.apk", 0, apk.length()); InputStream in = new FileInputStream(apk)) {
                        byte[] b = new byte[65536];
                        int n;
                        while ((n = in.read(b)) > 0) out.write(b, 0, n);
                        session.fsync(out);
                    }
                    Intent done = new Intent(c, KemasKiniReceiver.class);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
                    PendingIntent pending = PendingIntent.getBroadcast(c, sessionId, done, flags);
                    session.commit(pending.getIntentSender());
                }
                JSObject res = new JSObject();
                res.put("started", true);
                call.resolve(res);
            } catch (Exception e) {
                call.reject("Gagal kemas kini apps");
            }
        }).start();
    }
}
