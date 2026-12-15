package com.local.myrili;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 应用内检查更新：读 version.json，下载安装包，交给系统安装。 */
public final class Updater {

    public static final String BASE = "https://do-app-2647.surge.sh/";
    public static final String APK_NAME = "DO-latest.apk";

    public interface Cb {
        /** error 非空表示失败；否则看 hasNew */
        void done(boolean hasNew, String name, String error);
    }

    private Updater() {}

    public static boolean newer(int remote, int current) {
        return remote > current;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("Connection", "close");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IllegalStateException("HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    public static void check(final Activity a, final Cb cb) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    String text = get(BASE + "version.json?t=" + System.currentTimeMillis());
                    JSONObject o = new JSONObject(text);
                    final int remote = o.optInt("versionCode", 0);
                    final String name = o.optString("versionName", "");
                    int current = a.getPackageManager()
                            .getPackageInfo(a.getPackageName(), 0).versionCode;
                    final boolean hasNew = newer(remote, current);
                    a.runOnUiThread(new Runnable() {
                        public void run() { cb.done(hasNew, name, null); }
                    });
                } catch (final Exception e) {
                    a.runOnUiThread(new Runnable() {
                        public void run() { cb.done(false, "", e.getClass().getSimpleName()); }
                    });
                }
            }
        }, "do-update-check").start();
    }

    public static void download(final Activity a, final Cb cb) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    URL url = new URL(BASE + APK_NAME);
                    HttpURLConnection c = (HttpURLConnection) url.openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setRequestProperty("Accept", "*/*");
                    int code = c.getResponseCode();
                    if (code != 200) throw new IllegalStateException("HTTP " + code);

                    File dir = new File(a.getCacheDir(), "update");
                    if (!dir.exists()) dir.mkdirs();
                    final File apk = new File(dir, APK_NAME);
                    InputStream in = c.getInputStream();
                    FileOutputStream fo = new FileOutputStream(apk);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
                    fo.flush();
                    fo.close();
                    in.close();
                    c.disconnect();

                    a.runOnUiThread(new Runnable() {
                        public void run() { cb.done(true, "", null); }
                    });
                } catch (final Exception e) {
                    a.runOnUiThread(new Runnable() {
                        public void run() { cb.done(false, "", e.getClass().getSimpleName()); }
                    });
                }
            }
        }, "do-update-download").start();
    }

    /** 调起系统安装界面；没有「安装未知应用」权限时先去授权。 */
    public static void install(Activity a) {
        File apk = new File(new File(a.getCacheDir(), "update"), APK_NAME);
        if (!apk.exists()) {
            Toast.makeText(a, "安装包不存在，请重新下载", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 26
                    && !a.getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(a, "请允许 DO 安装未知应用，返回后再点一次", Toast.LENGTH_LONG).show();
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName()));
                a.startActivity(i);
                return;
            }
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(
                    Uri.parse("content://" + a.getPackageName() + ".apkprovider/" + APK_NAME),
                    "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(a, "没有可用的安装器", Toast.LENGTH_SHORT).show();
        }
    }
}
