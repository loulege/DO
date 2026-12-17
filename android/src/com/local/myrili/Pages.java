package com.local.myrili;

import android.app.Activity;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class Pages {

    public interface Nav {
        void openGoals();
        void openCountdownTab();
        void openScheduleTab();
        void openAllSchedules();
        void doNotifySettings();
        void doExport();
        void doImport();
        void doRestore();
        void doAbout();
        void doBatterySettings();
        void doTheme();
        void doAccent();
        void doCardStyle();
        void doBackground();
        void doUpdate();
        void reload();
        ArrayList<Model.Flash> flashes();
        void saveFlash(String text);
        void updateFlash(String id, String text);
        void deleteFlash(String id);
    }

    private final Activity a;
    private final Store st;
    private final Nav nav;
    /** 逾期提示用色。 */
    private static final int OVERDUE = 0xFFC0392B;

    public Pages(Activity a, Store st, Nav nav) {
        this.a = a;
        this.st = st;
        this.nav = nav;
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** 横向行里用的竖列：宽度按内容，绝不能占满整行（否则会把后面的列挤成 0 宽）。 */
    private LinearLayout hcol(int minWidthDp) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (minWidthDp > 0) l.setMinimumWidth(dp(minWidthDp));
        return l;
    }

    private ScrollView page(LinearLayout content) {
        ScrollView sv = new ScrollView(a);
        sv.setBackground(null);   // 背景统一由底下的 screen 画，翻页才不会有接缝
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        int p = dp(16);
        sv.setPadding(p, dp(4), p, dp(24));
        sv.addView(content);
        return sv;
    }

    private View empty(String main, String hint) {
        LinearLayout b = column();
        TextView t1 = Ui.tv(a, main, 14, Ui.MUTED, false);
        TextView t2 = Ui.tv(a, hint, 12, Ui.FAINT, false);
        t2.setPadding(0, dp(4), 0, 0);
        b.addView(t1);
        b.addView(t2);
        return b;
    }

    // ================= 首页 =================

    public View home() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        LinearLayout root = column();

        TextView big = Ui.tv(a, today.getMonthValue() + "月" + today.getDayOfMonth() + "日", 30, Ui.TEXT, true);
        TextView sub = Ui.tv(a, Calc.wd(today) + " · " + greet(now.getHour()) + " "
                + Calc.hm(LocalTime.of(now.getHour(), now.getMinute()))
                + " · " + Lunar.format(today), 13, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(14));
        root.addView(big);
        root.addView(sub);

        // 已逾期未完成的日程：首页也单独提醒一下
        int odCount = 0;
        for (Model.Schedule s : st.schedules) {
            LocalDate d = s.dateD();
            if (!"weekly".equals(s.repeat) && d != null && d.isBefore(today) && !s.doneOn(d)) odCount++;
        }
        if (odCount > 0) {
            LinearLayout oc = Ui.card(a);
            LinearLayout orow = Ui.row(a);
            orow.setPadding(dp(4), dp(4), dp(4), dp(4));
            orow.addView(Ui.tv(a, "⚠ " + odCount + " 条日程已逾期未完成", 14, OVERDUE, true));
            orow.addView(Ui.spacer(a));
            orow.addView(Ui.tv(a, "查看 ›", 13, Ui.ACCENT, false));
            orow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { nav.openAllSchedules(); }
            });
            oc.addView(orow);
            root.addView(oc);
        }

        // ---- 灵光一现：随手记下冒出来的想法 ----
        root.addView(flashCard(today));

        // ---- 待确认（通知识别出来的） ----
        final ArrayList<Pending.Item> pending = Pending.list(a);
        if (!pending.isEmpty()) {
            LinearLayout card = Ui.card(a);
            LinearLayout head = Ui.row(a);
            head.addView(Ui.tv(a, "待确认", 16, Ui.TEXT, true));
            head.addView(Ui.spacer(a));
            head.addView(Ui.tv(a, pending.size() + " 条", 12, Ui.ACCENT, false));
            card.addView(head);
            card.addView(Ui.gap(a, 8));
            for (int i = 0; i < pending.size(); i++) {
                final Pending.Item it = pending.get(i);
                LinearLayout wrap = new LinearLayout(a);
                wrap.setOrientation(LinearLayout.VERTICAL);
                wrap.setPadding(dp(4), dp(10), dp(4), dp(6));

                String shown = it.raw == null || it.raw.length() == 0 ? it.title : it.raw;
                TextView t = Ui.tv(a, shown, 15, Ui.TEXT, true);
                t.setMaxLines(3);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                wrap.addView(t);

                String metaStr = (it.source == null || it.source.length() == 0 ? "" : it.source + " · ")
                        + "识别为 " + pendingMeta(it);
                TextView meta = Ui.tv(a, metaStr, 11, Ui.FAINT, false);
                meta.setPadding(0, dp(3), 0, 0);
                wrap.addView(meta);

                LinearLayout btns = new LinearLayout(a);
                btns.setOrientation(LinearLayout.HORIZONTAL);
                btns.setGravity(Gravity.END);
                btns.setPadding(0, dp(8), 0, 0);

                TextView ok = Ui.tv(a, "添加", 13, Ui.ACCENT, true);
                ok.setPadding(dp(14), dp(6), dp(10), dp(6));
                ok.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { Pending.confirm(a, it.id); Alarms.cancelConfirm(a, it.id); nav.reload(); }
                });
                btns.addView(ok);

                TextView no = Ui.tv(a, "不要", 13, Ui.MUTED, false);
                no.setPadding(dp(10), dp(6), dp(6), dp(6));
                no.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { Pending.dismiss(a, it.id); Alarms.cancelConfirm(a, it.id); nav.reload(); }
                });
                btns.addView(no);
                wrap.addView(btns);

                // 点内容看完整文字
                wrap.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { pendingDetail(a, it); }
                });

                card.addView(wrap);
                if (i < pending.size() - 1) card.addView(Ui.hline(a, 2));
            }
            root.addView(card);
        }

        // ---- 今日安排 ----
        LinearLayout card = Ui.card(a);
        ArrayList<Model.Schedule> list = st.todays(today);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.tv(a, "今日安排", 16, Ui.TEXT, true));
        head.addView(Ui.spacer(a));
        head.addView(Ui.tv(a, list.size() == 0 ? "空" : list.size() + " 件", 12, Ui.MUTED, false));
        card.addView(head);
        card.addView(Ui.gap(a, 10));

        if (list.isEmpty()) {
            card.addView(empty("今天还没有安排", "点右上角 ＋ 加一条，或去「日程」看看本周"));
        } else {
            int nextIdx = nextIndex(list, now, today);
            for (int i = 0; i < list.size(); i++) {
                Model.Schedule s = list.get(i);
                card.addView(scheduleRow(s, today, true, i == nextIdx));
                if (i < list.size() - 1) card.addView(Ui.gap(a, 2));
            }
        }
        root.addView(card);

        // ---- 最近目标 ----
        ArrayList<Model.Goal> gs = new ArrayList<>(st.goals);
        Collections.sort(gs, new Comparator<Model.Goal>() {
            public int compare(Model.Goal x, Model.Goal y) { return y.percent() - x.percent(); }
        });
        if (!gs.isEmpty()) {
            LinearLayout gc = Ui.card(a);
            LinearLayout gh = Ui.row(a);
            gh.addView(Ui.tv(a, "最近目标", 16, Ui.TEXT, true));
            gh.addView(Ui.spacer(a));
            TextView more = Ui.tv(a, "全部 ›", 12, Ui.ACCENT, false);
            more.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { nav.openGoals(); }
            });
            gh.addView(more);
            gc.addView(gh);
            gc.addView(Ui.gap(a, 12));
            int n = Math.min(3, gs.size());
            for (int i = 0; i < n; i++) {
                gc.addView(goalRow(gs.get(i), true));
                if (i < n - 1) gc.addView(Ui.gap(a, 12));
            }
            root.addView(gc);
        }

        // ---- 倒数日 ----
        LinearLayout cc = Ui.card(a);
        LinearLayout ch = Ui.row(a);
        ch.addView(Ui.tv(a, "倒数日", 16, Ui.TEXT, true));
        ch.addView(Ui.spacer(a));
        TextView cmore = Ui.tv(a, "全部 ›", 12, Ui.ACCENT, false);
        cmore.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { nav.openCountdownTab(); }
        });
        ch.addView(cmore);
        cc.addView(ch);
        cc.addView(Ui.gap(a, 12));
        Model.Countdown pick = nearestCountdown();
        if (pick == null) {
            cc.addView(empty("还没有倒数日", "生日、考试、出行都可以记在这里"));
        } else {
            cc.addView(countdownRow(pick, true));
        }
        root.addView(cc);

        TextView foot = Ui.tv(a, "数据只存在这台手机 · 每天自动备份", 11, Ui.FAINT, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(8), 0, 0);
        root.addView(foot);

        return page(root);
    }

    private String greet(int hour) {
        if (hour < 6) return "夜深了";
        if (hour < 11) return "早上好";
        if (hour < 14) return "中午好";
        if (hour < 18) return "下午好";
        return "晚上好";
    }

    public Model.Countdown nearestCountdown() {
        return Model.nearestCountdown(st.countdowns, LocalDate.now());
    }

    // ================= 设置 =================

    public View settings() {
        LinearLayout root = column();

        root.addView(sectionLabel("通知"));
        boolean on = NotifyConfig.enabled(a);
        boolean granted = NotifyConfig.granted(a);
        String conn = NotifyConfig.connected(a);
        String beat = NotifyConfig.heartbeat(a);
        String sub = (on ? "已开启 · " : "已关闭 · ")
                + (granted ? "系统已授权" : "系统未授权")
                + (on && granted ? " · " + (conn.length() == 0 ? "监听未连接" : conn) : "")
                + (on && granted && beat.length() > 0 ? " · 心跳 " + beat : "");
        root.addView(settingCard("通知自动记录", sub, new View.OnClickListener() {
            public void onClick(View v) { nav.doNotifySettings(); }
        }));

        boolean ignoring = false;
        try {
            android.os.PowerManager pm = (android.os.PowerManager) a.getSystemService(android.content.Context.POWER_SERVICE);
            ignoring = pm != null && pm.isIgnoringBatteryOptimizations(a.getPackageName());
        } catch (Throwable ignored) {}
        root.addView(settingCard("电池优化（重要）",
                ignoring ? "已豁免，后台不容易被系统杀掉"
                        : "未豁免：国产系统可能杀掉监听，导致收不到微信通知",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doBatterySettings(); }
                }));

        String[] log = NotifyLog.recent(a);
        LinearLayout logCard = Ui.card(a);
        logCard.addView(Ui.tv(a, "最近识别记录", 13, Ui.MUTED, false));
        logCard.addView(Ui.gap(a, 8));
        if (log.length == 0) {
            logCard.addView(Ui.tv(a, "还没有记录。授权后收到带时间的消息，这里会写清楚处理结果。",
                    11, Ui.FAINT, false));
        } else {
            for (String line : log) {
                TextView t = Ui.tv(a, line, 11, Ui.TEXT, false);
                t.setPadding(0, dp(3), 0, dp(3));
                logCard.addView(t);
            }
        }
        root.addView(logCard);

        root.addView(sectionLabel("数据"));
        root.addView(settingCard("导出备份", "把全部数据存成文件，放到手机里",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doExport(); }
                }));
        root.addView(settingCard("导入备份", "从备份文件恢复",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doImport(); }
                }));
        root.addView(settingCard("从自动备份恢复", "现在有 " + st.snapshotCount() + " 份自动快照",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doRestore(); }
                }));

        root.addView(sectionLabel("外观"));
        root.addView(settingCard("主题", Theme.isGlass(a) ? "液态玻璃" : "原生界面",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doTheme(); }
                }));
        root.addView(settingCard("主题颜色",
                Theme.ACCENT_NAMES[Theme.accentIndex(a)],
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doAccent(); }
                }));
        String bg = Theme.getBg(a);
        root.addView(settingCard("背景图片",
                bg != null && bg.length() > 0 ? "已自定义（点这里换）" : "默认",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doBackground(); }
                }));
        root.addView(settingCard("卡片样式",
                Theme.CARD_NAMES[Theme.getCard(a)],
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doCardStyle(); }
                }));

        root.addView(sectionLabel("其他"));
        String curVer = "";
        try {
            curVer = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Exception ignored) {}
        root.addView(settingCard("检查更新", "当前 " + curVer + " · 应用内直接下载并安装（需联网）",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doUpdate(); }
                }));
        root.addView(settingCard("关于", "数据只在这台手机 · 不联网 · 不需要账号",
                new View.OnClickListener() {
                    public void onClick(View v) { nav.doAbout(); }
                }));

        return page(root);
    }

    private View settingCard(String title, String sub, View.OnClickListener on) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.tv(a, title, 15, Ui.TEXT, true));
        TextView s = Ui.tv(a, sub, 11, Ui.MUTED, false);
        s.setPadding(0, dp(3), 0, 0);
        card.addView(s);
        card.setOnClickListener(on);
        return card;
    }

    // ================= 日程 =================

    private String pendingMeta(Pending.Item it) {
        String head;
        if ("weekly".equals(it.repeat)) {
            StringBuilder sb = new StringBuilder("每周");
            ArrayList<Integer> wds = new ArrayList<Integer>(it.weekdays);
            Collections.sort(wds);
            for (Integer w : wds) sb.append(Calc.wdChar(w));
            head = sb.toString();
        } else {
            LocalDate dd = Calc.date(it.date);
            head = dd == null ? "只这一次" : Calc.mdCn(dd);
        }
        return head + " · " + it.start;
    }

    private void pendingDetail(final Activity a, final Pending.Item it) {
        new AlertDialog.Builder(a)
                .setTitle("待确认的日程")
                .setMessage(it.title + "\n\n" + pendingMeta(it))
                .setPositiveButton("添加", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { Pending.confirm(a, it.id); Alarms.cancelConfirm(a, it.id); nav.reload(); }
                })
                .setNegativeButton("不要", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { Pending.dismiss(a, it.id); Alarms.cancelConfirm(a, it.id); nav.reload(); }
                })
                .setNeutralButton("关闭", null)
                .show();
    }

    private View flashCard(final LocalDate today) {
        final ArrayList<Model.Flash> list = new ArrayList<Model.Flash>(nav.flashes());
        LinearLayout card = Ui.card(a);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.tv(a, "灵光一现", 16, Ui.TEXT, true));
        head.addView(Ui.spacer(a));
        if (!list.isEmpty()) {
            TextView all = Ui.tv(a, "全部 " + list.size() + " 条 ›", 12, Ui.ACCENT, false);
            all.setPadding(dp(6), dp(2), dp(2), dp(2));
            all.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { flashAll(list); }
            });
            head.addView(all);
        }
        card.addView(head);
        card.addView(Ui.gap(a, 8));

        LinearLayout row = Ui.row(a);
        final EditText input = new EditText(a);
        input.setHint("想到什么，随手记下…");
        input.setTextSize(15);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setBackground(null);
        input.setPadding(0, dp(8), 0, dp(8));
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.FAINT);
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView add = Ui.tv(a, "记下", 13, Ui.ACCENT, true);
        add.setPadding(dp(12), dp(8), dp(4), dp(8));
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { saveFlash(input); }
        });
        row.addView(add);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    saveFlash(input);
                    return true;
                }
                return false;
            }
        });
        card.addView(row);

        // 只显示最近两条，保持首页清爽
        if (!list.isEmpty()) {
            ArrayList<Model.Flash> sorted = new ArrayList<Model.Flash>(list);
            Collections.sort(sorted, new Comparator<Model.Flash>() {
                public int compare(Model.Flash x, Model.Flash y) {
                    return Long.compare(y.at, x.at);
                }
            });
            int show = Math.min(2, sorted.size());
            for (int i = 0; i < show; i++) {
                final Model.Flash f = sorted.get(i);
                card.addView(Ui.hline(a, 2));
                LinearLayout line = new LinearLayout(a);
                line.setOrientation(LinearLayout.VERTICAL);
                line.setPadding(dp(2), dp(8), dp(2), dp(4));
                TextView t = Ui.tv(a, f.text, 14, Ui.TEXT, false);
                t.setMaxLines(2);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                line.addView(t);
                TextView when = Ui.tv(a, flashTime(f.at), 11, Ui.FAINT, false);
                when.setPadding(0, dp(3), 0, 0);
                line.addView(when);
                line.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { flashDetail(f); }
                });
                card.addView(line);
            }
        }
        return card;
    }

    private void saveFlash(EditText input) {
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.length() == 0) return;
        nav.saveFlash(text);
        input.setText("");
    }

    private static String flashTime(long at) {
        if (at <= 0) return "";
        long diff = System.currentTimeMillis() - at;
        if (diff < 60 * 1000L) return "刚刚";
        if (diff < 60 * 60 * 1000L) return (diff / 60000L) + " 分钟前";
        if (diff < 24 * 60 * 60 * 1000L) return (diff / 3600000L) + " 小时前";
        if (diff < 48 * 60 * 60 * 1000L) return "昨天";
        java.time.Instant ins = java.time.Instant.ofEpochMilli(at);
        LocalDate d = ins.atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        return (d.getMonthValue()) + "月" + d.getDayOfMonth() + "日";
    }

    private void flashDetail(final Model.Flash f) {
        // 只读查看：完整文字 + 时间，不主动弹键盘
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        final TextView text = Ui.tv(a, f.text, 15, Ui.TEXT, false);
        text.setTextIsSelectable(true);
        text.setLineSpacing(dp(2), 1f);
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(text);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int maxH = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.45f);
        box.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.min(maxH, ViewGroup.LayoutParams.WRAP_CONTENT)));

        TextView hint = Ui.tv(a, "双击文字可修改", 11, Ui.FAINT, false);
        hint.setPadding(0, dp(8), 0, dp(4));
        box.addView(hint);

        final android.view.GestureDetector gd = new android.view.GestureDetector(a,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    public boolean onDoubleTap(android.view.MotionEvent e) {
                        if (holder[0] != null) holder[0].dismiss();
                        flashEdit(f);
                        return true;
                    }
                    public boolean onDown(android.view.MotionEvent e) { return true; }
                });
        text.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, android.view.MotionEvent ev) {
                gd.onTouchEvent(ev);
                return false;
            }
        });

        AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle(flashTime(f.at))
                .setView(box)
                .setPositiveButton("关闭", null)
                .setNegativeButton("删除", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { nav.deleteFlash(f.id); }
                })
                .create();
        dlg.show();
        holder[0] = dlg;
    }

    /** 双击后才进入的编辑状态（这时才会弹键盘）。 */
    private void flashEdit(final Model.Flash f) {
        final EditText edit = new EditText(a);
        edit.setText(f.text);
        edit.setTextSize(15);
        edit.setSelection(edit.getText().length());
        FrameLayout box = new FrameLayout(a);
        int pad = dp(20);
        box.setPadding(pad, dp(8), pad, 0);
        box.addView(edit, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(a)
                .setTitle("修改灵光")
                .setView(box)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String t = edit.getText().toString().trim();
                        if (t.length() > 0) nav.updateFlash(f.id, t);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void flashAll(ArrayList<Model.Flash> list) {
        ArrayList<Model.Flash> sorted = new ArrayList<Model.Flash>(list);
        Collections.sort(sorted, new Comparator<Model.Flash>() {
            public int compare(Model.Flash x, Model.Flash y) {
                return Long.compare(y.at, x.at);
            }
        });
        String[] items = new String[sorted.size()];
        for (int i = 0; i < sorted.size(); i++) {
            String t = sorted.get(i).text;
            items[i] = (t.length() > 40 ? t.substring(0, 40) + "…" : t) + "  ·  " + flashTime(sorted.get(i).at);
        }
        new AlertDialog.Builder(a)
                .setTitle("全部灵光")
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { flashDetail(sorted.get(w)); }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    public View schedule(boolean unused) {
        LinearLayout root = column();
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        LinearLayout head = Ui.row(a);
        head.setPadding(dp(4), 0, dp(4), dp(8));
        head.addView(Ui.tv(a, "近期安排", 13, Ui.MUTED, false));
        head.addView(Ui.spacer(a));
        TextView all = Ui.tv(a, "全部 ›", 13, Ui.ACCENT, false);
        all.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { nav.openAllSchedules(); }
        });
        head.addView(all);
        root.addView(head);

        int odN = Housekeeping.overdue(st.schedules, today).size();
        if (odN > 0) {
            LinearLayout oc = Ui.card(a);
            LinearLayout orow = Ui.row(a);
            orow.setPadding(dp(4), dp(4), dp(4), dp(4));
            orow.addView(Ui.tv(a, "⚠ " + odN + " 条日程已逾期未完成", 14, OVERDUE, true));
            orow.addView(Ui.spacer(a));
            orow.addView(Ui.tv(a, "查看 ›", 13, Ui.ACCENT, false));
            orow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { nav.openAllSchedules(); }
            });
            oc.addView(orow);
            root.addView(oc);
        }

        ArrayList<Model.Occurrence> list = Model.upcoming(st.schedules, today, now, 8);
        if (list.isEmpty()) {
            LinearLayout card = Ui.card(a);
            card.addView(empty("接下来没有安排", "点右上角 ＋ 添加一条日程"));
            root.addView(card);
            return page(root);
        }

        int nextIdx = -1;
        for (int i = 0; i < list.size(); i++) {
            Model.Occurrence o = list.get(i);
            if (o.schedule.doneOn(o.day)) continue;
            if (o.day.isAfter(today) || now.isBefore(o.start)) { nextIdx = i; break; }
        }

        LocalDate lastDay = null;
        LinearLayout card = null;
        for (int i = 0; i < list.size(); i++) {
            Model.Occurrence o = list.get(i);
            if (lastDay == null || !o.day.equals(lastDay)) {
                if (card != null) root.addView(card);
                card = Ui.card(a);
                card.addView(dayHeader(o.day, today));
                card.addView(Ui.gap(a, 6));
                lastDay = o.day;
            }
            card.addView(scheduleRow(o.schedule, o.day, true, i == nextIdx));
            card.addView(Ui.gap(a, 2));
        }
        if (card != null) root.addView(card);
        return page(root);
    }

    private View dayHeader(LocalDate day, LocalDate today) {
        LinearLayout h = Ui.row(a);
        String label;
        if (day.equals(today)) label = "今天";
        else if (day.equals(today.plusDays(1))) label = "明天";
        else label = Calc.wd(day);
        h.addView(Ui.tv(a, label + "  " + day.getMonthValue() + "." + day.getDayOfMonth(), 14,
                day.equals(today) ? Ui.ACCENT : Ui.TEXT, true));
        h.addView(Ui.spacer(a));
        return h;
    }

    /** 全部日程：按「下一次发生」从近到远排。 */
    public View allSchedules() {
        LinearLayout root = column();
        final LocalDate today = LocalDate.now();

        // 已完成的「只这一次」日程：完成后的第二天自动删除
        st.purgeCompletedOnce(today);

        ArrayList<Model.Schedule> overdue = new ArrayList<Model.Schedule>();
        ArrayList<Model.Schedule> all = new ArrayList<Model.Schedule>();
        for (Model.Schedule s : st.schedules) {
            LocalDate d = s.dateD();
            if (!"weekly".equals(s.repeat) && d != null && d.isBefore(today) && !s.doneOn(d)) {
                overdue.add(s);
            } else {
                all.add(s);
            }
        }

        if (st.schedules.isEmpty()) {
            LinearLayout card = Ui.card(a);
            card.addView(empty("还没有日程", "点右上角 ＋ 添加一条"));
            root.addView(card);
            return page(root);
        }

        // ---- 已逾期未完成：单独一块放最上面，更醒目 ----
        if (!overdue.isEmpty()) {
            Collections.sort(overdue, new Comparator<Model.Schedule>() {
                public int compare(Model.Schedule x, Model.Schedule y) {
                    return x.dateD().compareTo(y.dateD());
                }
            });
            LinearLayout card = Ui.card(a);
            LinearLayout head = Ui.row(a);
            head.addView(Ui.tv(a, "⚠ 已逾期", 16, OVERDUE, true));
            head.addView(Ui.spacer(a));
            head.addView(Ui.tv(a, overdue.size() + " 条未完成", 12, OVERDUE, false));
            card.addView(head);
            card.addView(Ui.gap(a, 6));
            for (int i = 0; i < overdue.size(); i++) {
                Model.Schedule s = overdue.get(i);
                card.addView(overdueRow(s, today));
                if (i < overdue.size() - 1) card.addView(Ui.hline(a, 6));
            }
            root.addView(card);
        }

        if (all.isEmpty()) return page(root);

        Collections.sort(all, new Comparator<Model.Schedule>() {
            public int compare(Model.Schedule x, Model.Schedule y) {
                LocalDate dx = Model.nextDate(x, today);
                LocalDate dy = Model.nextDate(y, today);
                if (dx == null && dy == null) return 0;
                if (dx == null) return 1;
                if (dy == null) return -1;
                boolean pastX = dx.isBefore(today);
                boolean pastY = dy.isBefore(today);
                if (pastX != pastY) return pastX ? 1 : -1;
                if (!dx.equals(dy)) return dx.compareTo(dy);
                return x.startT().compareTo(y.startT());
            }
        });

        LinearLayout card = Ui.card(a);
        for (int i = 0; i < all.size(); i++) {
            Model.Schedule s = all.get(i);
            card.addView(allRow(s, Model.nextDate(s, today), today));
            if (i < all.size() - 1) card.addView(Ui.hline(a, 6));
        }
        root.addView(card);
        return page(root);
    }

    /** 逾期的未完成日程行：显示逾期天数，右边可直接打勾完成。 */
    private View overdueRow(final Model.Schedule s, final LocalDate today) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(8), dp(8), dp(8), dp(8));

        LinearLayout mid = column();
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = Ui.tv(a, s.title, 15, Ui.TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(title);

        final LocalDate d = s.dateD();
        long days = java.time.temporal.ChronoUnit.DAYS.between(d, today);
        String when = "原定 " + Calc.mdCn(d) + " " + Calc.hm(s.startT())
                + (s.endT().isAfter(s.startT()) ? "–" + Calc.hm(s.endT()) : "")
                + " · 逾期 " + days + " 天";
        TextView meta = Ui.tv(a, when, 11, OVERDUE, false);
        meta.setPadding(0, dp(3), 0, 0);
        mid.addView(meta);
        r.addView(mid);

        final TextView ck = Ui.check(a, false);
        ck.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                s.setDone(d, true);
                st.save();
                Alarms.rescheduleAll(a);
                nav.reload();
            }
        });
        r.addView(ck);

        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Dialogs.schedule(a, st, s, new Runnable() {
                    public void run() { nav.reload(); }
                });
            }
        });
        return r;
    }

    private View allRow(final Model.Schedule s, LocalDate next, LocalDate today) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(8), dp(6), dp(8), dp(6));

        LinearLayout mid = hcol(0);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = Ui.tv(a, s.title, 15, Ui.TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(title);

        String when;
        if ("weekly".equals(s.repeat)) {
            ArrayList<Integer> wds = new ArrayList<Integer>(s.weekdays);
            Collections.sort(wds);
            StringBuilder sb = new StringBuilder("每周");
            for (Integer i : wds) sb.append(Calc.wdChar(i));
            when = sb.toString();
        } else {
            when = "只这一次";
        }
        when += " · " + Calc.hm(s.startT()) + (s.endT().isAfter(s.startT()) ? "–" + Calc.hm(s.endT()) : "");
        if (next != null) {
            if (next.isBefore(today)) when += " · 已过 " + Calc.mdCn(next);
            else if (next.equals(today)) when += " · 今天";
            else when += " · 下次 " + Calc.mdCn(next);
            if (s.doneOn(next)) when += " · 已完成";
        }
        TextView meta = Ui.tv(a, when, 11, Ui.FAINT, false);
        meta.setPadding(0, dp(3), 0, 0);
        mid.addView(meta);
        r.addView(mid);

        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Dialogs.schedule(a, st, s, new Runnable() {
                    public void run() { nav.reload(); }
                });
            }
        });
        return r;
    }

    /** 今天第一件还没到点、也没打勾的事。 */
    private int nextIndex(ArrayList<Model.Schedule> list, LocalTime now, LocalDate today) {
        for (int i = 0; i < list.size(); i++) {
            Model.Schedule x = list.get(i);
            if (!x.doneOn(today) && now.isBefore(x.startT())) return i;
        }
        return -1;
    }

    private View scheduleRow(final Model.Schedule s, final LocalDate day, boolean showCheck, boolean isNext) {
        LocalTime nowT = LocalTime.now();
        boolean isToday = day.equals(LocalDate.now());
        boolean done = s.doneOn(day);
        LocalTime stT = s.startT();
        LocalTime enT = s.endT();
        boolean running = isToday && !done && !nowT.isBefore(stT) && nowT.isBefore(enT);

        LinearLayout r = Ui.row(a);
        r.setPadding(dp(8), dp(9), dp(8), dp(9));
        if (running) r.setBackground(Ui.rounded(Ui.glass ? Ui.accentFaded(0x3D) : Ui.ACCENT_TINT, 14, a));

        LinearLayout tc = hcol(50);
        TextView stv = Ui.tv(a, Calc.hm(stT), 13, running ? Ui.ACCENT : (done ? Ui.FAINT : Ui.TEXT), true);
        tc.addView(stv);
        if (enT.isAfter(stT)) {
            TextView etv = Ui.tv(a, Calc.hm(enT), 11, Ui.FAINT, false);
            etv.setPadding(0, dp(2), 0, 0);
            tc.addView(etv);
        }
        r.addView(tc);
        r.addView(Ui.gap(a, 10));

        LinearLayout mid = column();
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout titleRow = Ui.row(a);
        TextView title = Ui.tv(a, s.title, 15, done ? Ui.FAINT : (running ? Ui.ACCENT : Ui.TEXT), !done && running);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (done) title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        titleRow.addView(title);
        mid.addView(titleRow);

        String meta = metaOf(s);
        if (meta.length() > 0) {
            TextView m = Ui.tv(a, meta, 11, Ui.FAINT, false);
            m.setPadding(0, dp(3), 0, 0);
            mid.addView(m);
        }
        r.addView(mid);

        if (showCheck) {
            final TextView ck = Ui.check(a, done);
            ck.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    s.setDone(day, !s.doneOn(day));
                    st.save();
                    Alarms.rescheduleAll(a);
                    nav.reload();
                }
            });
            r.addView(ck);
        } else {
            r.addView(Ui.tv(a, done ? "✓" : "", 15, Ui.ACCENT, true));
        }

        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Dialogs.schedule(a, st, s, new Runnable() {
                    public void run() { nav.reload(); }
                });
            }
        });
        return r;
    }

    private String metaOf(Model.Schedule s) {
        String m;
        if ("weekly".equals(s.repeat) && !s.weekdays.isEmpty()) {
            StringBuilder sb = new StringBuilder("每周");
            ArrayList<Integer> wd = new ArrayList<>(s.weekdays);
            Collections.sort(wd);
            for (Integer i : wd) sb.append(Calc.wdChar(i));
            m = sb.toString();
        } else {
            m = "只这一次";
        }
        if (s.remind) m += " · 提醒";
        return m;
    }

    // ================= 倒数日 =================

    public View countdown() {
        LocalDate today = LocalDate.now();
        LinearLayout root = column();

        ArrayList<Model.Countdown> future = new ArrayList<>();
        ArrayList<Model.Countdown> past = new ArrayList<>();
        for (Model.Countdown c : st.countdowns) {
            LocalDate d = c.dateD();
            if (d == null) continue;
            LocalDate eff = c.yearly ? Calc.nextYearly(d, today) : d;
            if (Calc.days(today, eff) >= 0) future.add(c); else past.add(c);
        }
        Collections.sort(future, new Comparator<Model.Countdown>() {
            public int compare(Model.Countdown x, Model.Countdown y) {
                return Long.compare(effDays(x), effDays(y));
            }
        });
        Collections.sort(past, new Comparator<Model.Countdown>() {
            public int compare(Model.Countdown x, Model.Countdown y) {
                return Long.compare(-effDays(x), -effDays(y));
            }
        });

        root.addView(sectionLabel("还在前面"));
        if (future.isEmpty()) {
            LinearLayout card = Ui.card(a);
            card.addView(empty("还没有要等的日子", "生日、考试、出行、发工资都可以记一条"));
            root.addView(card);
        } else {
            LinearLayout card = Ui.card(a);
            for (int i = 0; i < future.size(); i++) {
                card.addView(countdownRow(future.get(i), false));
                if (i < future.size() - 1) card.addView(Ui.hline(a, 8));
            }
            root.addView(card);
        }

        if (!past.isEmpty()) {
            root.addView(sectionLabel("已经过去"));
            LinearLayout card = Ui.card(a);
            for (int i = 0; i < past.size(); i++) {
                card.addView(countdownRow(past.get(i), false));
                if (i < past.size() - 1) card.addView(Ui.hline(a, 8));
            }
            root.addView(card);
        }
        return page(root);
    }

    private long effDays(Model.Countdown c) {
        return Model.daysFor(c, LocalDate.now());
    }

    private TextView sectionLabel(String s) {
        TextView t = Ui.tv(a, s, 12, Ui.MUTED, false);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(4), dp(6), 0, dp(8));
        return t;
    }

    private View countdownRow(final Model.Countdown c, boolean compact) {
        LocalDate today = LocalDate.now();
        LocalDate d = c.dateD();
        long n = effDays(c);
        boolean isPast = n < 0;
        long abs = Math.abs(n);

        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(2), 0, dp(2));

        LinearLayout num = hcol(compact ? 62 : 58);
        TextView big = Ui.tv(a, String.valueOf(abs), compact ? 30 : 26, isPast ? Ui.FAINT : Ui.ACCENT, true);
        big.setGravity(Gravity.START);
        num.addView(big);
        TextView unit = Ui.tv(a, isPast ? "天前" : "天后", 11, Ui.MUTED, false);
        unit.setPadding(0, dp(1), 0, 0);
        num.addView(unit);
        r.addView(num);

        r.addView(Ui.gap(a, 8));

        LinearLayout mid = column();
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cdTitle = Ui.tv(a, c.title, compact ? 16 : 15, isPast ? Ui.MUTED : Ui.TEXT, true);
        cdTitle.setMaxLines(2);
        cdTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(cdTitle);
        String sub;
        if (n == 0) sub = "就是今天";
        else if (isPast) sub = "已经过去 " + abs + " 天";
        else sub = "还剩 " + abs + " 天";
        if (c.lunar) {
            sub += " · 每年农历" + Lunar.formatMonthDay(c.lunarMonth, c.lunarDay);
            LocalDate eff = Model.effectiveDate(c, today);
            if (eff != null) sub += "（公历 " + Calc.mdCn(eff) + "）";
        } else if (d != null) {
            sub += " · " + (c.yearly ? "每年 " + d.getMonthValue() + "月" + d.getDayOfMonth() + "日"
                    : Calc.ymdCn(d));
        }
        TextView s2 = Ui.tv(a, sub, 11, Ui.FAINT, false);
        s2.setPadding(0, dp(3), 0, 0);
        mid.addView(s2);
        r.addView(mid);

        if (c.yearly) r.addView(Ui.tag(a, "每年", Ui.ACCENT, Ui.ACCENT_TINT));

        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Dialogs.countdown(a, st, c, new Runnable() {
                    public void run() { nav.reload(); }
                });
            }
        });
        return r;
    }

    // ================= 目标 =================

    public View goals() {
        LinearLayout root = column();
        if (st.goals.isEmpty()) {
            LinearLayout card = Ui.card(a);
            card.addView(empty("还没有目标", "比如：存钱 5000 元、读完 12 本书"));
            root.addView(card);
        } else {
            LinearLayout card = Ui.card(a);
            for (int i = 0; i < st.goals.size(); i++) {
                card.addView(goalRow(st.goals.get(i), false));
                if (i < st.goals.size() - 1) card.addView(Ui.gap(a, 16));
            }
            root.addView(card);
        }
        TextView add = Ui.tv(a, "＋ 添加目标", 14, Ui.ACCENT, true);
        add.setGravity(Gravity.CENTER);
        add.setPadding(0, dp(14), 0, dp(14));
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Dialogs.goal(a, st, null, new Runnable() {
                    public void run() { nav.reload(); }
                });
            }
        });
        root.addView(add);
        return page(root);
    }

    private View goalRow(final Model.Goal g, boolean compact) {
        LinearLayout b = column();
        LinearLayout top = Ui.row(a);
        top.addView(Ui.tv(a, g.title, compact ? 14 : 15, Ui.TEXT, true));
        top.addView(Ui.spacer(a));
        top.addView(Ui.tv(a, num(g.current) + " / " + num(g.target) + (g.unit.length() > 0 ? " " + g.unit : ""),
                11, Ui.MUTED, false));
        b.addView(top);
        b.addView(Ui.progress(a, g.percent()));
        b.addView(Ui.tv(a, g.percent() + "%" + (g.percent() >= 100 ? " · 已完成 🎉" : ""), 11, Ui.FAINT, false));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Dialogs.goal(a, st, g, new Runnable() {
                    public void run() { nav.reload(); }
                });
            }
        });
        return b;
    }

    private String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.0001) return String.valueOf((long) Math.rint(v));
        return String.valueOf(Math.round(v * 10) / 10.0);
    }
}
