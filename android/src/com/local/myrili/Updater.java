package com.local.myrili;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 应用内检查更新：两个更新源并重（不偏袒任何一个）。
 * 1) 同时请求两边的 version.json，谁成功算谁；都成功取版本号更高的
 * 2) 下载时两边一起下，谁先下完用谁
 */
public final class Updater {

    public static final String[] BASES = {
            "https://do-app-2647.surge.sh/",
            "https://github.com/loulege/DO/releases/latest/download/"
    };
    /** 兼容旧用法：默认的网页地址。 */
    public static final String BASE = BASES[0];
    public static final String APK_NAME = "DO-latest.apk";
    private static final String VERSION_FILE = "version.json";

    public interface Cb {
        /** error 非空表示失败；否则看 hasNew */
        void done(boolean hasNew, String name, String error);
    }

    private Updater() {}

    public static boolean newer(int remote, int current) {
        return remote > current;
    }

    private static byte[] fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("Connection", "close");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IllegalStateException("HTTP " + code);
            InputStream in = c.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            return bos.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    public static void check(final Activity a, final Cb cb) {
        final int count = BASES.length;
        final Object lock = new Object();
        final int[] done = {0};
        final int[] bestCode = {-1};
        final String[] bestName = {""};
        final boolean[] anyOk = {false};
        final String[] lastErr = {""};
        final boolean[] replied = {false};
        final int current;
        try {
            current = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            cb.done(false, "", "version");
            return;
        }
        final android.os.Handler handler =
                new android.os.Handler(android.os.Looper.getMainLooper());
        // 任一个源先成功就先出结果；另一个 600ms 内如果报出更新的版本再改用它
        final Runnable finish = new Runnable() {
            public void run() {
                synchronized (lock) {
                    if (replied[0]) return;
                    replied[0] = true;
                    final boolean ok = anyOk[0];
                    final boolean hasNew = ok && newer(bestCode[0], current);
                    final String nm = bestName[0];
                    final String err = ok ? null : lastErr[0];
                    cb.done(hasNew, nm, err);
                }
            }
        };

        for (final String base : BASES) {
            new Thread(new Runnable() {
                public void run() {
                    try {
                        byte[] bytes = fetch(base + VERSION_FILE);
                        JSONObject o = new JSONObject(new String(bytes, "UTF-8"));
                        int code = o.optInt("versionCode", 0);
                        String name = o.optString("versionName", "");
                        synchronized (lock) {
                            boolean first = code > 0 && !anyOk[0];
                            if (code > bestCode[0]) {
                                bestCode[0] = code;
                                bestName[0] = name;
                            }
                            if (code > 0) anyOk[0] = true;
                            done[0]++;
                            if (first) handler.postDelayed(finish, 600);
                            if (done[0] == count) handler.post(finish);
                        }
                    } catch (final Exception e) {
                        synchronized (lock) {
                            lastErr[0] = e.getClass().getSimpleName();
                            done[0]++;
                            if (done[0] == count) handler.post(finish);
                        }
                    }
                }
            }, "do-update-check").start();
        }
    }

    public static void download(final Activity a, final Cb cb) {
        final Object lock = new Object();
        final boolean[] finished = {false};
        final int[] done = {0};
        final String[] lastErr = {""};

        for (final String base : BASES) {
            new Thread(new Runnable() {
                public void run() {
                    try {
                        URL url = new URL(base + APK_NAME);
                        HttpURLConnection c = (HttpURLConnection) url.openConnection();
                        c.setConnectTimeout(10000);
                        c.setReadTimeout(30000);
                        c.setInstanceFollowRedirects(true);
                        c.setRequestProperty("Accept", "*/*");
                        int code = c.getResponseCode();
                        if (code != 200) throw new IllegalStateException("HTTP " + code);

                        File dir = new File(a.getCacheDir(), "update");
                        if (!dir.exists()) dir.mkdirs();
                        File tmp = new File(dir, "dl-" + Math.abs(base.hashCode()) + ".apk");
                        InputStream in = c.getInputStream();
                        FileOutputStream fo = new FileOutputStream(tmp);
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            synchronized (lock) {
                                if (finished[0]) { fo.close(); in.close(); c.disconnect(); tmp.delete(); return; }
                            }
                            fo.write(buf, 0, n);
                        }
                        fo.flush();
                        fo.close();
                        in.close();
                        c.disconnect();

                        synchronized (lock) {
                            if (finished[0]) { tmp.delete(); return; }
                            finished[0] = true;
                            File target = new File(dir, APK_NAME);
                            if (target.exists()) target.delete();
                            if (!tmp.renameTo(target)) {
                                // 跨文件系统或失败：直接覆盖保存
                                tmp.delete();
                                throw new IllegalStateException("save");
                            }
                        }
                        a.runOnUiThread(new Runnable() {
                            public void run() { cb.done(true, "", null); }
                        });
                    } catch (final Exception e) {
                        synchronized (lock) {
                            lastErr[0] = e.getClass().getSimpleName();
                            done[0]++;
                            if (done[0] == BASES.length && !finished[0]) {
                                finished[0] = true;
                                a.runOnUiThread(new Runnable() {
                                    public void run() { cb.done(false, "", lastErr[0]); }
                                });
                            }
                        }
                    } finally {
                        synchronized (lock) {
                            if (done[0] < BASES.length) done[0]++;
                        }
                    }
                }
            }, "do-update-download").start();
        }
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
