package com.local.myrili;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import java.util.ArrayList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;

public class MainActivity extends Activity implements Pages.Nav {

    private static final int REQ_NOTIFY = 100;
    private static final int REQ_EXPORT = 201;
    private static final int REQ_IMPORT = 202;

    private Store store;
    private SwipeFrame content;
    private static final int REQ_BG = 51;
    private FrameLayout screenView;
    private LinearLayout barView;
    private TextView titleView;
    private android.widget.ImageView fab;
    private TextView tabHome, tabSchedule, tabCountdown, tabSettings;
    private int tab = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);

        Window w = getWindow();
        Ui.glass = Theme.isGlass(this);
        Ui.cardStyle = Theme.getCard(this);
        Ui.applyAccent(Theme.getAccent(this));
        // 状态栏透明，让背景（尤其是液态玻璃的渐变）一直延伸到最顶
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Ui.glass ? 0x00FFFFFF : Ui.BG);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);

        setContentView(buildShell());
        Alarms.ensureChannel(this);
        Alarms.rescheduleAll(this);
        askNotifyPermission();
        refresh();
        autoCheckUpdate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store != null) {
            try { store.purgeCompletedOnce(java.time.LocalDate.now()); } catch (Throwable ignored) {}
            refresh();
            Alarms.rescheduleAll(this);
        }
        // 进软件就把通知栏里的待办清掉，直接在首页的待确认卡片里处理
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancelAll();
        } catch (Throwable ignored) {}
        rebindListener();
        Alarms.scheduleHeartbeat(this);
        autoCheckUpdate();
    }

    /** 授权后服务可能没绑上，这里主动请求一次重连。 */
    private void rebindListener() {
        if (!NotifyConfig.granted(this) || !NotifyConfig.enabled(this)) return;
        try {
            android.service.notification.NotificationListenerService.requestRebind(
                    new android.content.ComponentName(this, NotifyListener.class));
        } catch (Throwable ignored) {}

        if (NotifyConfig.connected(this).length() == 0) {
            android.content.SharedPreferences sp = getSharedPreferences("app", MODE_PRIVATE);
            long last = sp.getLong("rebindToast", 0);
            long now = System.currentTimeMillis();
            if (now - last > 10 * 60 * 1000) {
                sp.edit().putLong("rebindToast", now).apply();
                Toast.makeText(this, "通知监听刚断开，已自动重连；还收不到就去设置里点「重新连接监听」",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onRestoreInstanceState(Bundle in) {
        super.onRestoreInstanceState(in);
        tab = in.getInt("tab", Tabs.HOME);
        refresh();
    }

    @Override
    public void onBackPressed() {
        if (tab == 4) { tab = 1; refresh(); return; }
        if (tab != 0) {
            tab = 0;
            refresh();
        } else {
            super.onBackPressed();
        }
    }

    // ---------------- 界面骨架 ----------------

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Ui.dp(this, 24);
    }

    private View buildShell() {
        FrameLayout screen = new FrameLayout(this);
        screenView = screen;
        screen.setBackground(Ui.background(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        barView = bar;
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int ph = Ui.dp(this, 18);
        bar.setPadding(ph, statusBarHeight() + Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 4));

        titleView = Ui.tv(this, "首页", 22, Ui.TEXT, true);
        bar.addView(titleView);
        bar.addView(Ui.spacer(this));
        if (Ui.glass) bar.setBackgroundColor(0x1FFFFFFF);
        root.addView(bar);

        content = new SwipeFrame(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        content.setLayoutParams(clp);
        content.setListener(new SwipeFrame.Listener() {
            public void onSwiped(int dir) {
                int next = Tabs.swipe(tab, dir);
                if (next == tab) {
                    content.bounce();
                    return;
                }
                tab = next;
                refresh();
                content.enterFrom(dir);
            }
        });
        content.setPreview(new SwipeFrame.Preview() {
            private int target = -1;

            public View viewFor(int dir) {
                target = Tabs.swipe(tab, dir);
                if (target == tab) return null;
                return buildPage(target);
            }

            public void commit(int dir) {
                if (target >= 0 && target != tab) tab = target;
                refresh();
            }
        });
        root.addView(content);

        LinearLayout navWrap = new LinearLayout(this);
        navWrap.setOrientation(LinearLayout.VERTICAL);
        navWrap.setBackgroundColor(Ui.glass ? 0xCCFFFFFF : Ui.CARD);

        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        navWrap.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));

        tabHome = navItem("首页");
        tabSchedule = navItem("日程");
        tabCountdown = navItem("倒数日");
        tabSettings = navItem("设置");
        nav.addView(tabHome);
        nav.addView(tabSchedule);
        nav.addView(tabCountdown);
        nav.addView(tabSettings);
        navWrap.addView(nav);
        root.addView(navWrap);

        tabHome.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tab = Tabs.HOME; refresh(); }
        });
        tabSchedule.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tab = Tabs.SCHEDULE; refresh(); }
        });
        tabCountdown.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tab = Tabs.COUNTDOWN; refresh(); }
        });
        tabSettings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tab = Tabs.SETTINGS; refresh(); }
        });

        screen.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 右下角钢笔：加日程 / 加倒数日
        fab = new android.widget.ImageView(this);
        fab.setImageResource(R.drawable.ic_pen);
        fab.setBackground(Ui.rounded(Ui.ACCENT, 28, this));
        int pad = Ui.dp(this, 15);
        fab.setPadding(pad, pad, pad, pad);
        fab.setClickable(true);
        fab.setElevation(Ui.dp(this, 6));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                Ui.dp(this, 56), Ui.dp(this, 56));
        flp.gravity = Gravity.END | Gravity.BOTTOM;
        flp.rightMargin = Ui.dp(this, 18);
        flp.bottomMargin = Ui.dp(this, 86);
        fab.setLayoutParams(flp);
        fab.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onAdd(); }
        });
        screen.addView(fab);

        return screen;
    }

    private TextView navItem(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private void styleNav() {
        // 首页 0 / 目标 3 → 首页；日程 1 / 全部 4 → 日程；倒数日 2；设置 5
        int active;
        if (tab == Tabs.HOME || tab == Tabs.GOALS) active = 0;
        else if (tab == Tabs.SCHEDULE || tab == Tabs.ALL) active = 1;
        else if (tab == Tabs.COUNTDOWN) active = 2;
        else active = 3;
        TextView[] all = new TextView[]{tabHome, tabSchedule, tabCountdown, tabSettings};
        for (int i = 0; i < all.length; i++) {
            all[i].setTextColor(i == active ? Ui.ACCENT : Ui.MUTED);
            all[i].setTypeface(i == active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private String titleOf() {
        if (tab == Tabs.HOME) return "首页";
        if (tab == Tabs.SCHEDULE) return "日程";
        if (tab == Tabs.COUNTDOWN) return "倒数日";
        if (tab == Tabs.ALL) return "全部日程";
        if (tab == Tabs.SETTINGS) return "设置";
        return "目标";
    }

    private View buildPage(int which) {
        Pages p = new Pages(this, store, this);
        if (which == Tabs.HOME) return p.home();
        if (which == Tabs.SCHEDULE) return p.schedule(false);
        if (which == Tabs.COUNTDOWN) return p.countdown();
        if (which == Tabs.ALL) return p.allSchedules();
        if (which == Tabs.SETTINGS) return p.settings();
        return p.goals();
    }

    /** 换外观时保留当前页的滚动位置，方便对着设置页预览。 */
    private void refreshKeepingScroll() {
        int keep = 0;
        if (content != null && content.getChildCount() > 0
                && content.getChildAt(0) instanceof android.widget.ScrollView) {
            keep = ((android.widget.ScrollView) content.getChildAt(0)).getScrollY();
        }
        refresh();
        final int y = keep;
        if (y > 0 && content != null && content.getChildCount() > 0) {
            final View v = content.getChildAt(0);
            v.post(new Runnable() {
                public void run() {
                    if (v instanceof android.widget.ScrollView) ((android.widget.ScrollView) v).scrollTo(0, y);
                }
            });
        }
    }

    private void refresh() {
        if (content == null) return;
        titleView.setText(titleOf());
        styleNav();
        content.removeAllViews();
        content.addView(buildPage(tab));
        if (fab != null) fab.setVisibility(tab == Tabs.SETTINGS ? View.GONE : View.VISIBLE);
    }

    /** 主题 / 配色 / 卡片 / 背景变化后，就地刷新，不重建页面。 */
    private void reapplyLook() {
        Ui.glass = Theme.isGlass(this);
        Ui.cardStyle = Theme.getCard(this);
        Ui.applyAccent(Theme.getAccent(this));
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Ui.glass ? 0x00FFFFFF : Ui.BG);
        if (screenView != null) screenView.setBackground(Ui.background(this));
        if (barView != null) barView.setBackgroundColor(Ui.glass ? 0x1FFFFFFF : 0x00000000);
        refreshKeepingScroll();
    }

    // ---------------- Pages.Nav ----------------

    /** 启动时静默检查一次更新；有新版本才弹窗。8 小时内不重复检查，同一版本一天只提醒一次。 */
    private void autoCheckUpdate() {
        final SharedPreferences sp = getSharedPreferences("app", MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - sp.getLong("lastAutoCheck", 0L) < 10L * 60L * 1000L) return;
        Updater.check(this, new Updater.Cb() {
            public void done(boolean hasNew, final String name, String error) {
                // 只有检查成功才记时间，网络失败下次进来还能再试
                if (error == null) sp.edit().putLong("lastAutoCheck", System.currentTimeMillis()).apply();
                if (error != null || !hasNew) return;
                String today = java.time.LocalDate.now().toString();
                if (name.equals(sp.getString("promptedVer", ""))
                        && today.equals(sp.getString("promptedDay", ""))) {
                    return;
                }
                sp.edit().putString("promptedVer", name).putString("promptedDay", today).apply();
                String cur;
                try {
                    cur = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                } catch (Exception e) {
                    cur = "";
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("发现新版本 " + name)
                        .setMessage("当前版本 " + cur + "。\n\n现在更新吗？下载完成后会交给系统安装，数据不会丢。")
                        .setPositiveButton("立即更新", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { startUpdateDownload(); }
                        })
                        .setNegativeButton("以后再说", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                toast("之后可以在 设置 → 检查更新 里更新");
                            }
                        })
                        .show();
            }
        });
    }

    public void doUpdate() {
        toast("正在检查更新…");
        final String curName;
        try {
            curName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return;
        }
        Updater.check(this, new Updater.Cb() {
            public void done(boolean hasNew, final String name, final String error) {
                if (error != null) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("检查更新失败")
                            .setMessage("连不上更新服务器（" + error + "）。\n\n也可以打开网页版手动下载。")
                            .setPositiveButton("打开网页版", new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface d, int w) { openWeb(); }
                            })
                            .setNegativeButton("关闭", null)
                            .show();
                    return;
                }
                if (!hasNew) {
                    toast("已经是最新版本 " + curName);
                    return;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("发现新版本 " + name)
                        .setMessage("当前 " + curName + "，新版本 " + name + "。\n\n下载完成后会交给系统安装，数据不会丢。")
                        .setPositiveButton("下载并安装", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { startUpdateDownload(); }
                        })
                        .setNeutralButton("网页下载", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { openWeb(); }
                        })
                        .setNegativeButton("以后再说", null)
                        .show();
            }
        });
    }

    /** 兜底：用浏览器打开网页版。 */
    private void openWeb() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Updater.BASE)));
        } catch (Exception e) {
            toast("这台手机没有浏览器");
        }
    }

    private void startUpdateDownload() {
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("正在下载新版本")
                .setMessage("请稍候…")
                .setCancelable(false)
                .show();
        Updater.download(this, new Updater.Cb() {
            public void done(boolean ok, String name, String error) {
                try { dlg.dismiss(); } catch (Exception ignored) {}
                if (error != null) {
                    toast("下载失败：" + error);
                    return;
                }
                Updater.install(MainActivity.this);
            }
        });
    }

    public ArrayList<Model.Flash> flashes() { return store.flashes; }

    public void saveFlash(String text) {
        store.flashes.add(new Model.Flash(Store.uid(), text, System.currentTimeMillis()));
        // 最多留 300 条，防止无限堆积
        while (store.flashes.size() > 300) store.flashes.remove(0);
        store.save();
        refresh();
        toast("记下了");
    }

    public void updateFlash(String id, String text) {
        for (Model.Flash f : store.flashes) {
            if (f.id.equals(id)) f.text = text;
        }
        store.save();
        refresh();
    }

    public void deleteFlash(String id) {
        for (int i = store.flashes.size() - 1; i >= 0; i--) {
            if (store.flashes.get(i).id.equals(id)) store.flashes.remove(i);
        }
        store.save();
        refresh();
    }

    public void openGoals() { tab = 3; refresh(); }

    public void openCountdownTab() { tab = 2; refresh(); }

    public void openScheduleTab() { tab = 1; refresh(); }

    public void openAllSchedules() { tab = Tabs.ALL; refresh(); }

    public void doNotifySettings() { notifySettings(); }

    public void doExport() { exportBackup(); }

    public void doImport() { importBackup(); }

    public void doRestore() { restoreSnapshot(); }

    public void doAbout() { about(); }

    public void doTheme() {
        final String[] items = {"原生界面", "液态玻璃"};
        new AlertDialog.Builder(this)
                .setTitle("外观主题")
                .setSingleChoiceItems(items, Theme.isGlass(this) ? 1 : 0,
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                Theme.set(MainActivity.this, which == 1 ? Theme.GLASS : Theme.NATIVE);
                                d.dismiss();
                                reapplyLook();
                            }
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    public void doCardStyle() {
        new AlertDialog.Builder(this)
                .setTitle("卡片样式")
                .setSingleChoiceItems(Theme.CARD_NAMES, Theme.getCard(this),
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                Theme.setCard(MainActivity.this, which);
                                d.dismiss();
                                reapplyLook();
                            }
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    public void doBackground() {
        new AlertDialog.Builder(this)
                .setTitle("背景图片")
                .setItems(new String[]{"从相册选择", "恢复默认背景"},
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                if (which == 0) pickBackground();
                                else { Theme.setBg(MainActivity.this, ""); reapplyLook(); }
                            }
                        })
                .show();
    }

    private void pickBackground() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "选择背景图片"), REQ_BG);
        } catch (Exception e) {
            toast("这台手机没有可用的图片选择器");
        }
    }

    private void saveBackground(Uri uri) {
        java.io.InputStream in = null;
        java.io.FileOutputStream out = null;
        try {
            in = getContentResolver().openInputStream(uri);
            java.io.File f = new java.io.File(getFilesDir(), "bg_theme.img");
            out = new java.io.FileOutputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            showCropper(f);
        } catch (Exception e) {
            toast("这张图片读不了，换一张试试");
        } finally {
            try { if (out != null) out.close(); } catch (Exception ignored) {}
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    private void showCropper(final java.io.File f) {
        android.graphics.Bitmap bm = Ui.decode(f);
        if (bm == null) { toast("这张图片读不了，换一张试试"); return; }
        final BgCropperView cv = new BgCropperView(this);
        cv.setBitmap(bm);
        cv.setInitial(Theme.getBgZoom(this), Theme.getBgFocusX(this), Theme.getBgFocusY(this));
        FrameLayout box = new FrameLayout(this);
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
        box.addView(cv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));
        new AlertDialog.Builder(this)
                .setTitle("调整背景：拖动选位置，双指缩放")
                .setView(box)
                .setPositiveButton("用这张", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Theme.setBg(MainActivity.this, f.getAbsolutePath());
                        Theme.setBgFraming(MainActivity.this, cv.getZoom(),
                                cv.getFocusX(), cv.getFocusY());
                        reapplyLook();
                        toast("背景已更新");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    public void doAccent() {
        new AlertDialog.Builder(this)
                .setTitle("主题颜色")
                .setSingleChoiceItems(Theme.ACCENT_NAMES, Theme.accentIndex(this),
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                Theme.setAccent(MainActivity.this, Theme.ACCENT_COLORS[which]);
                                d.dismiss();
                                reapplyLook();
                            }
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    public void doBatterySettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            i.setData(Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception ignored) {
                toast("请到 系统设置 → 应用 → DO → 电池，选择「不限制」");
            }
        }
    }

    public void reload() { refresh(); }

    private Runnable reloader() {
        return new Runnable() {
            public void run() { reload(); }
        };
    }

    // ---------------- 添加 ----------------

    private void onAdd() {
        if (tab == Tabs.HOME) {
            new AlertDialog.Builder(this)
                    .setTitle("添加")
                    .setItems(new String[]{"一句话记日程", "手动添加日程",
                                    "一句话记倒数日", "手动添加倒数日", "添加目标"},
                            new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int which) {
                            if (which == 0) addByText();
                            else if (which == 1) Dialogs.schedule(MainActivity.this, store, null, reloader());
                            else if (which == 2) addCountdownByText();
                            else if (which == 3) Dialogs.countdown(MainActivity.this, store, null, reloader());
                            else Dialogs.goal(MainActivity.this, store, null, reloader());
                        }
                    })
                    .show();
        } else if (tab == Tabs.SCHEDULE || tab == Tabs.ALL) {
            new AlertDialog.Builder(this)
                    .setItems(new String[]{"一句话记日程", "手动添加日程"},
                            new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int which) {
                            if (which == 0) addByText();
                            else Dialogs.schedule(MainActivity.this, store, null, reloader());
                        }
                    })
                    .show();
        } else if (tab == Tabs.COUNTDOWN) {
            new AlertDialog.Builder(this)
                    .setItems(new String[]{"一句话记倒数日", "手动添加倒数日"},
                            new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int which) {
                            if (which == 0) addCountdownByText();
                            else Dialogs.countdown(MainActivity.this, store, null, reloader());
                        }
                    })
                    .show();
        } else {
            Dialogs.goal(this, store, null, reloader());
        }
    }

    private void about() {
        new AlertDialog.Builder(this)
                .setTitle("关于 DO")
                .setMessage("DO · DayOrder —— 日子有序。do 也是「去做」。\n\n"
                        + "数据只存在这台手机里，不联网、不需要账号。\n\n"
                        + "每次改动都会自动留一份快照，最多保留 20 份，在「设置」里可以恢复。\n\n"
                        + "卸载 App 会连数据一起删除，记得先用「导出备份」存一份到手机下载目录。")
                .setPositiveButton("知道了", null)
                .show();
    }

    // ---------------- 一句话记日程 ----------------

    private void addByText() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("例如：明天下午3点开会 1小时");
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setTextSize(16);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 4));
        box.addView(et);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("一句话记日程")
                .setView(sv)
                .setPositiveButton("识别", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String text = et.getText().toString();
                TextParser.Draft p = TextParser.parse(text, LocalDate.now(), LocalTime.now());
                if (p == null || (!p.hasDate && !p.hasTime)) {
                    toast("没认出时间和日期，换个说法试试，或者手动添加");
                    return;
                }
                dlg.dismiss();
                Model.Schedule draft = new Model.Schedule();
                draft.title = p.title;
                draft.remind = true;
                if (p.weekly) {
                    draft.repeat = "weekly";
                    draft.weekdays.clear();
                    draft.weekdays.addAll(p.weekdays);
                    draft.date = "";
                } else {
                    draft.repeat = "once";
                    draft.date = p.date == null ? LocalDate.now().toString() : p.date.toString();
                }
                draft.start = Calc.hm(p.start);
                draft.end = Calc.hm(p.end);
                Dialogs.schedule(MainActivity.this, store, draft, true, reloader());
            }
        });
    }

    // ---------------- 通知识别设置 ----------------

    private void notifySettings() {
        final boolean granted = NotifyConfig.granted(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 6), p, 0);

        box.addView(Ui.tv(this, granted ? "系统已授权，能读通知" : "系统还没授权，点下面一行去打开",
                13, granted ? Ui.ACCENT : 0xFFB4453C, true));

        String conn = NotifyConfig.connected(this);
        String any = NotifyConfig.lastAny(this);

        TextView connView = Ui.tv(this,
                "监听服务：" + (conn.length() == 0 ? "没连上" : conn),
                11, conn.length() == 0 ? 0xFFB4453C : Ui.ACCENT, false);
        connView.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(connView);

        String wxSeen = NotifyConfig.wechatSeen(this);
        String otherSeen = NotifyConfig.otherSeen(this);

        TextView anyView = Ui.tv(this,
                "最近收到的通知：" + (any.length() == 0 ? "还没有（系统一条都没给过）" : any),
                11, any.length() == 0 ? Ui.MUTED : Ui.TEXT, false);
        anyView.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(anyView);

        TextView wxView = Ui.tv(this,
                "微信最近一次通知：" + (wxSeen.length() == 0 ? "从来没收到过" : wxSeen)
                        + (otherSeen.length() == 0 ? "" : "（其它 App：" + otherSeen + "）"),
                11, wxSeen.length() == 0 ? 0xFFB4453C : Ui.ACCENT, false);
        wxView.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(wxView);

        String beat = NotifyConfig.heartbeat(this);
        TextView beatView = Ui.tv(this,
                "心跳：" + (beat.length() == 0 ? "还没有（进程可能被系统杀过）" : beat + " 存活")
                        + " · 每 20 分钟自动重连一次",
                11, beat.length() == 0 ? Ui.MUTED : Ui.TEXT, false);
        beatView.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(beatView);

        TextView tip = Ui.tv(this,
                "提示：在微信聊天界面里看消息时，微信不会弹通知，App 也就收不到。"
                        + "测试请把微信切到后台或锁屏后再让对方发。",
                11, Ui.MUTED, false);
        tip.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(tip);

        TextView rebind = Ui.tv(this, "重新连接监听 ›", 13, Ui.ACCENT, false);
        rebind.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        rebind.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                rebindListener();
                Toast.makeText(MainActivity.this, "已请求重连，重新打开本页可看状态",
                        Toast.LENGTH_SHORT).show();
            }
        });
        box.addView(rebind);

        TextView open = Ui.tv(this, "去系统设置里授权 ›", 14, Ui.ACCENT, false);
        open.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { NotifyConfig.openSettings(MainActivity.this); }
        });
        box.addView(open);

        final android.widget.CheckBox on = new android.widget.CheckBox(this);
        on.setText("开启：从通知自动记日程");
        on.setTextSize(15);
        on.setChecked(NotifyConfig.enabled(this));
        box.addView(on);

        final android.widget.CheckBox wx = new android.widget.CheckBox(this);
        wx.setText("微信");
        wx.setTextSize(15);
        wx.setChecked(NotifyConfig.wechat(this));
        box.addView(wx);

        final android.widget.CheckBox smsBox = new android.widget.CheckBox(this);
        smsBox.setTextSize(15);
        String smsPkg = NotifyConfig.smsPkg(this);
        smsBox.setText(smsPkg == null ? "短信（这台手机没找到短信应用）" : "短信");
        smsBox.setEnabled(smsPkg != null);
        smsBox.setChecked(smsPkg != null && NotifyConfig.sms(this));
        box.addView(smsBox);

        final android.widget.CheckBox confirmBox = new android.widget.CheckBox(this);
        confirmBox.setText("识别后先问我，点「添加」才写入");
        confirmBox.setTextSize(15);
        confirmBox.setChecked(NotifyConfig.needConfirm(this));
        box.addView(confirmBox);

        String seen = NotifyConfig.lastSeen(this);
        TextView seenView = Ui.tv(this, seen.length() == 0
                        ? "还没读到通知（授权后让别人给你发一条试试）"
                        : "最近读到：" + seen,
                11, seen.length() == 0 ? Ui.FAINT : Ui.ACCENT, false);
        seenView.setPadding(0, Ui.dp(this, 12), 0, 0);
        box.addView(seenView);

        TextView note = Ui.tv(this, "只认明确写了日期或时间的消息，普通聊天不会被记成日程。"
                + "文字只在本机解析，不联网、不上传。", 11, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
        box.addView(note);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("通知自动记录")
                .setView(sv)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        NotifyConfig.setEnabled(MainActivity.this, on.isChecked());
                        NotifyConfig.setWechat(MainActivity.this, wx.isChecked());
                        NotifyConfig.setSms(MainActivity.this, smsBox.isChecked());
                        NotifyConfig.setNeedConfirm(MainActivity.this, confirmBox.isChecked());
                        if (!on.isChecked()) {
                            Toast.makeText(MainActivity.this, "已关闭", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (!NotifyConfig.granted(MainActivity.this)) {
                            Toast.makeText(MainActivity.this,
                                    "还差一步：在系统里允许「我的日子」读取通知",
                                    Toast.LENGTH_LONG).show();
                            NotifyConfig.openSettings(MainActivity.this);
                        } else {
                            Toast.makeText(MainActivity.this,
                                    "已开启，收到带时间的消息会自动记下",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------- 一句话记倒数日 ----------------

    private void addCountdownByText() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("例如：每年 3 月 8 日 妇女节");
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setTextSize(16);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 4));
        box.addView(et);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("一句话记倒数日")
                .setView(sv)
                .setPositiveButton("识别", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String text = et.getText().toString();
                CountdownParser.Draft d = CountdownParser.parse(text, LocalDate.now());
                if (d == null) {
                    toast("没认出日期，换个说法试试，比如「每年3月8日妇女节」");
                    return;
                }
                dlg.dismiss();
                Model.Countdown draft = new Model.Countdown();
                draft.title = d.title;
                draft.date = d.date.toString();
                draft.yearly = d.yearly;
                draft.lunar = d.lunar;
                if (d.lunar) {
                    draft.lunarMonth = d.lunarMonth;
                    draft.lunarDay = d.lunarDay;
                }
                Dialogs.countdown(MainActivity.this, store, draft, true, reloader());
            }
        });
    }

    // ---------------- 备份 ----------------

    private void restoreSnapshot() {
        final String text = store.recoverBackup();
        if (text == null) {
            toast("还没有自动备份");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("从自动备份恢复")
                .setMessage("现在有 " + store.snapshotCount() + " 份自动快照，会用最近一份替换当前数据。确定吗？")
                .setPositiveButton("恢复", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        try {
                            store.importJson(text);
                            Alarms.rescheduleAll(MainActivity.this);
                            tab = 0;
                            refresh();
                            toast("已从自动备份恢复");
                        } catch (Exception e) {
                            toast("恢复失败：" + e.getMessage());
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void exportBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "我的日子-备份-" + LocalDate.now() + ".json");
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            toast("这台手机没有找到文件保存界面");
        }
    }

    private void importBackup() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            toast("这台手机没有找到文件选择界面");
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_BG) {
            saveBackground(uri);
            return;
        }
        if (req == REQ_EXPORT) {
            try {
                OutputStream out = getContentResolver().openOutputStream(uri);
                out.write(store.toJson().getBytes(StandardCharsets.UTF_8));
                out.flush();
                out.close();
                toast("备份已保存");
            } catch (Exception e) {
                toast("保存失败：" + e.getClass().getSimpleName());
            }
        } else if (req == REQ_IMPORT) {
            final String text;
            try {
                text = readText(uri);
            } catch (Exception e) {
                toast("这个文件读不出来");
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("导入备份")
                    .setMessage("导入会覆盖现在的全部日程、倒数日和目标，确定吗？")
                    .setPositiveButton("覆盖导入", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            try {
                                store.importJson(text);
                                Alarms.rescheduleAll(MainActivity.this);
                                tab = 0;
                                refresh();
                                toast("已恢复");
                            } catch (Exception e) {
                                toast("导入失败：" + e.getMessage());
                            }
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
        }
    }

    private String readText(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    // ---------------- 权限 ----------------

    private void askNotifyPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIFY);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (req == REQ_NOTIFY) {
            if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
                Alarms.rescheduleAll(this);
            } else {
                toast("没有通知权限，到点不会弹提醒");
            }
        }
    }

    private void checkExactAlarm() {
        if (Build.VERSION.SDK_INT < 31) return;
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        if (am == null || am.canScheduleExactAlarms()) return;
        SharedPreferences sp = getSharedPreferences("app", MODE_PRIVATE);
        if (sp.getBoolean("asked_exact", false)) return;
        sp.edit().putBoolean("asked_exact", true).apply();
        new AlertDialog.Builder(this)
                .setTitle("让提醒更准时")
                .setMessage("系统默认会推迟提醒。允许「闹钟和提醒」后，日程才能准点响。")
                .setPositiveButton("去允许", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        try {
                            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        } catch (Exception ignored) {}
                    }
                })
                .setNegativeButton("以后再说", null)
                .show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
