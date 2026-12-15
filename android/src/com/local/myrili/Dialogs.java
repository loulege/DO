package com.local.myrili;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;

public class Dialogs {

    private static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    private static ScrollView wrap(Context c, View body) {
        ScrollView sv = new ScrollView(c);
        sv.addView(body);
        return sv;
    }

    private static LinearLayout box(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 20);
        l.setPadding(p, Ui.dp(c, 8), p, 0);
        return l;
    }

    private static EditText field(Context c, String hint, String value, int inputType) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(16);
        e.setSingleLine(true);
        if (inputType != 0) e.setInputType(inputType);
        return e;
    }

    private static void paintChip(View v, boolean on) {
        Context c = v.getContext();
        v.setBackground(Ui.rounded(on ? Ui.ACCENT_TINT : 0xFFF1EFE8, 10, c));
        ((TextView) v).setTextColor(on ? Ui.ACCENT : Ui.MUTED);
        ((TextView) v).setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    // ================= 日程 =================

    public static void schedule(final Activity a, final Store st, final Model.Schedule src, final Runnable done) {
        schedule(a, st, src, src == null, done);
    }

    /** forceNew=true 时即使带了内容，也当作新条目保存（用于文字识别预填）。 */
    public static void schedule(final Activity a, final Store st, final Model.Schedule src,
                                final boolean forceNew, final Runnable done) {
        final boolean isNew = forceNew;
        final Model.Schedule s = src == null ? new Model.Schedule() : src;
        final Context c = a;

        LinearLayout body = box(c);

        final EditText title = field(c, "做什么，例如：健身", s.title, 0);
        body.addView(title);

        final CheckBox weekly = new CheckBox(c);
        weekly.setText("每周重复");
        weekly.setTextSize(15);
        weekly.setChecked("weekly".equals(s.repeat));
        body.addView(weekly);

        final LocalDate[] date = { s.dateD() == null ? LocalDate.now() : s.dateD() };
        final TextView dateRow = Ui.tv(c, "", 15, Ui.ACCENT, false);
        dateRow.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
        body.addView(dateRow);

        final boolean[] wd = new boolean[8];
        if (!s.weekdays.isEmpty()) {
            for (Integer i : s.weekdays) wd[i.intValue()] = true;
        } else {
            wd[LocalDate.now().getDayOfWeek().getValue()] = true;
        }

        final LinearLayout chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 10));
        for (int i = 1; i <= 7; i++) {
            final int idx = i;
            final TextView chip = new TextView(c);
            chip.setText(Calc.wdChar(i));
            chip.setTextSize(14);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, Ui.dp(c, 9), 0, Ui.dp(c, 9));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
            chip.setLayoutParams(lp);
            paintChip(chip, wd[i]);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    wd[idx] = !wd[idx];
                    paintChip(v, wd[idx]);
                }
            });
            chips.addView(chip);
        }
        body.addView(chips);

        final LocalTime[] start = { s.startT() };
        final LocalTime[] end = { s.endT() };
        final TextView startLabel = Ui.tv(c, "", 15, Ui.TEXT, false);
        final TextView endLabel = Ui.tv(c, "", 15, Ui.TEXT, false);

        final Runnable paintTimes = new Runnable() {
            public void run() {
                startLabel.setText("开始  " + Calc.hm(start[0]));
                endLabel.setText("结束  " + Calc.hm(end[0]));
            }
        };
        paintTimes.run();

        startLabel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new TimePickerDialog(c, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker view, int h, int m) {
                        start[0] = LocalTime.of(h, m);
                        if (!end[0].isAfter(start[0])) end[0] = start[0].plusHours(1);
                        paintTimes.run();
                    }
                }, start[0].getHour(), start[0].getMinute(), true).show();
            }
        });
        endLabel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new TimePickerDialog(c, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker view, int h, int m) {
                        end[0] = LocalTime.of(h, m);
                        paintTimes.run();
                    }
                }, end[0].getHour(), end[0].getMinute(), true).show();
            }
        });
        LinearLayout timeRow = new LinearLayout(c);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        startLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        endLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        startLabel.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        endLabel.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        timeRow.addView(startLabel);
        timeRow.addView(endLabel);
        body.addView(timeRow);

        final CheckBox remind = new CheckBox(c);
        remind.setText("到点提醒");
        remind.setTextSize(15);
        remind.setChecked(s.remind);
        remind.setPadding(0, Ui.dp(c, 8), 0, 0);
        body.addView(remind);

        final Runnable paintDate = new Runnable() {
            public void run() {
                dateRow.setText("日期  " + date[0].getYear() + "年" + date[0].getMonthValue() + "月"
                        + date[0].getDayOfMonth() + "日 · " + Calc.wd(date[0]));
            }
        };
        paintDate.run();

        dateRow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new DatePickerDialog(c, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker view, int y, int mo, int d) {
                        date[0] = LocalDate.of(y, mo + 1, d);
                        paintDate.run();
                    }
                }, date[0].getYear(), date[0].getMonthValue() - 1, date[0].getDayOfMonth()).show();
            }
        });

        final Runnable syncMode = new Runnable() {
            public void run() {
                boolean w = weekly.isChecked();
                dateRow.setVisibility(w ? View.GONE : View.VISIBLE);
                chips.setVisibility(w ? View.VISIBLE : View.GONE);
            }
        };
        weekly.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean checked) {
                syncMode.run();
            }
        });
        syncMode.run();

        AlertDialog.Builder b = new AlertDialog.Builder(a);
        b.setTitle(isNew ? "新日程" : "编辑日程");
        b.setView(wrap(c, body));
        b.setPositiveButton("保存", null);
        b.setNegativeButton("取消", null);
        if (!isNew) b.setNeutralButton("删除", null);
        final AlertDialog d = b.create();
        d.show();

        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String t = title.getText().toString().trim();
                if (t.length() == 0) { toast(c, "给它起个名字"); return; }
                if (weekly.isChecked()) {
                    ArrayList<Integer> list = new ArrayList<>();
                    for (int i = 1; i <= 7; i++) if (wd[i]) list.add(i);
                    if (list.isEmpty()) { toast(c, "至少选一个星期几"); return; }
                    s.repeat = "weekly";
                    s.weekdays.clear();
                    s.weekdays.addAll(list);
                    s.date = "";
                } else {
                    s.repeat = "once";
                    s.date = date[0].toString();
                }
                if (!end[0].isAfter(start[0])) {
                    toast(c, "结束时间要晚于开始时间");
                    return;
                }
                s.title = t;
                s.start = Calc.hm(start[0]);
                s.end = Calc.hm(end[0]);
                s.remind = remind.isChecked();
                if (s.id == null || s.id.length() == 0) s.id = Store.uid();
                if (isNew) {
                    if (Duplicates.find(st.schedules, s, null) != null) {
                        toast(c, "已经有一条一样的日程了");
                        return;
                    }
                    st.schedules.add(s);
                }
                st.save();
                Alarms.rescheduleAll(a);

                String when;
                if ("weekly".equals(s.repeat)) {
                    ArrayList<Integer> wds = new ArrayList<Integer>(s.weekdays);
                    java.util.Collections.sort(wds);
                    StringBuilder sb = new StringBuilder("每周");
                    for (Integer i : wds) sb.append(Calc.wdChar(i));
                    when = sb.toString() + " " + s.start;
                } else {
                    LocalDate dd = Calc.date(s.date);
                    when = (dd == null ? s.date : Calc.ymdCn(dd)) + " " + s.start;
                }
                Toast.makeText(a, "已保存：" + when, Toast.LENGTH_SHORT).show();

                done.run();
                d.dismiss();
            }
        });

        if (!isNew) {
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    st.schedules.remove(s);
                    st.save();
                    Alarms.rescheduleAll(a);
                    done.run();
                    d.dismiss();
                }
            });
        }
    }

    // ================= 倒数日 =================

    public static void countdown(final Activity a, final Store st, final Model.Countdown src, final Runnable done) {
        countdown(a, st, src, src == null, done);
    }

    public static void countdown(final Activity a, final Store st, final Model.Countdown src,
                                 final boolean forceNew, final Runnable done) {
        final boolean isNew = forceNew;
        final Model.Countdown cd = src == null ? new Model.Countdown() : src;
        final Context c = a;

        LinearLayout body = box(c);
        final EditText title = field(c, "什么日子，例如：生日", cd.title, 0);
        body.addView(title);

        final LocalDate[] date = { cd.dateD() == null ? LocalDate.now().plusDays(1) : cd.dateD() };
        final TextView dateRow = Ui.tv(c, "", 15, Ui.ACCENT, false);
        dateRow.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 14));
        body.addView(dateRow);

        final Runnable paintDate = new Runnable() {
            public void run() {
                dateRow.setText("日期  " + date[0].getYear() + "年" + date[0].getMonthValue() + "月"
                        + date[0].getDayOfMonth() + "日 · " + Calc.wd(date[0]));
            }
        };
        paintDate.run();

        dateRow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new DatePickerDialog(c, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker view, int y, int mo, int d) {
                        date[0] = LocalDate.of(y, mo + 1, d);
                        paintDate.run();
                    }
                }, date[0].getYear(), date[0].getMonthValue() - 1, date[0].getDayOfMonth()).show();
            }
        });

        final CheckBox yearly = new CheckBox(c);
        yearly.setText("每年重复（生日、纪念日）");
        yearly.setTextSize(15);
        yearly.setChecked(cd.yearly);
        body.addView(yearly);

        final CheckBox lunar = new CheckBox(c);
        lunar.setText("按农历（农历生日、忌日）");
        lunar.setTextSize(15);
        lunar.setChecked(cd.lunar);
        body.addView(lunar);

        final int[] lMonth = {cd.lunarMonth < 1 || cd.lunarMonth > 12 ? 1 : cd.lunarMonth};
        final int[] lDay = {cd.lunarDay < 1 || cd.lunarDay > 30 ? 1 : cd.lunarDay};

        LinearLayout lunarRow = new LinearLayout(c);
        lunarRow.setOrientation(LinearLayout.HORIZONTAL);
        lunarRow.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 10));

        final TextView monthPick = Ui.tv(c, "", 15, Ui.ACCENT, false);
        final TextView dayPick = Ui.tv(c, "", 15, Ui.ACCENT, false);
        monthPick.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dayPick.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Runnable paintLunar = new Runnable() {
            public void run() {
                monthPick.setText("农历 " + Lunar.monthName(lMonth[0]));
                dayPick.setText(Lunar.dayName(lDay[0]));
            }
        };
        paintLunar.run();

        monthPick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String[] items = new String[12];
                for (int i = 1; i <= 12; i++) items[i - 1] = Lunar.monthName(i);
                new AlertDialog.Builder(c).setTitle("农历月份")
                        .setItems(items, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dlg, int which) {
                                lMonth[0] = which + 1;
                                paintLunar.run();
                            }
                        }).show();
            }
        });
        dayPick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String[] items = new String[30];
                for (int i = 1; i <= 30; i++) items[i - 1] = Lunar.dayName(i);
                new AlertDialog.Builder(c).setTitle("农历日期")
                        .setItems(items, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dlg, int which) {
                                lDay[0] = which + 1;
                                paintLunar.run();
                            }
                        }).show();
            }
        });
        lunarRow.addView(monthPick);
        lunarRow.addView(dayPick);
        body.addView(lunarRow);

        final Runnable syncMode = new Runnable() {
            public void run() {
                boolean isLunar = lunar.isChecked();
                dateRow.setVisibility(isLunar ? View.GONE : View.VISIBLE);
                lunarRow.setVisibility(isLunar ? View.VISIBLE : View.GONE);
                yearly.setChecked(isLunar || yearly.isChecked());
                yearly.setEnabled(!isLunar);
                if (isLunar) yearly.setChecked(true);
            }
        };
        lunar.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean checked) {
                syncMode.run();
            }
        });
        syncMode.run();

        AlertDialog.Builder b = new AlertDialog.Builder(a);
        b.setTitle(isNew ? "新倒数日" : "编辑倒数日");
        b.setView(wrap(c, body));
        b.setPositiveButton("保存", null);
        b.setNegativeButton("取消", null);
        if (!isNew) b.setNeutralButton("删除", null);
        final AlertDialog d = b.create();
        d.show();

        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String t = title.getText().toString().trim();
                if (t.length() == 0) { toast(c, "给它起个名字"); return; }
                cd.title = t;
                cd.lunar = lunar.isChecked();
                if (cd.lunar) {
                    cd.yearly = true;
                    cd.lunarMonth = lMonth[0];
                    cd.lunarDay = lDay[0];
                    cd.date = "";
                } else {
                    cd.date = date[0].toString();
                    cd.yearly = yearly.isChecked();
                }
                if (cd.id == null || cd.id.length() == 0) cd.id = Store.uid();
                if (isNew) st.countdowns.add(cd);
                st.save();
                done.run();
                d.dismiss();
            }
        });

        if (!isNew) {
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    st.countdowns.remove(cd);
                    st.save();
                    done.run();
                    d.dismiss();
                }
            });
        }
    }

    // ================= 目标 =================

    public static void goal(final Activity a, final Store st, final Model.Goal src, final Runnable done) {
        final boolean isNew = src == null;
        final Model.Goal g = isNew ? new Model.Goal() : src;
        final Context c = a;

        LinearLayout body = box(c);
        final EditText title = field(c, "想做成什么，例如：存钱", g.title, 0);
        body.addView(title);

        final EditText target = field(c, "目标数值，例如 5000", isNew ? "" : trimNum(g.target),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        target.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
        body.addView(target);

        final EditText current = field(c, "已经完成多少", isNew ? "0" : trimNum(g.current),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        current.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
        body.addView(current);

        final EditText unit = field(c, "单位，可空，例如：元 / 本 / 公里", g.unit, 0);
        unit.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
        body.addView(unit);

        AlertDialog.Builder b = new AlertDialog.Builder(a);
        b.setTitle(isNew ? "新目标" : "编辑目标");
        b.setView(wrap(c, body));
        b.setPositiveButton("保存", null);
        b.setNegativeButton("取消", null);
        if (!isNew) b.setNeutralButton("删除", null);
        final AlertDialog d = b.create();
        d.show();

        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String t = title.getText().toString().trim();
                if (t.length() == 0) { toast(c, "给它起个名字"); return; }
                double tg = parse(target.getText().toString(), -1);
                double cur = parse(current.getText().toString(), 0);
                if (tg <= 0) { toast(c, "目标数值要大于 0"); return; }
                g.title = t;
                g.target = tg;
                g.current = Math.max(0, cur);
                g.unit = unit.getText().toString().trim();
                if (isNew) st.goals.add(g);
                st.save();
                done.run();
                d.dismiss();
            }
        });

        if (!isNew) {
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    st.goals.remove(g);
                    st.save();
                    done.run();
                    d.dismiss();
                }
            });
        }
    }

    private static double parse(String s, double def) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static String trimNum(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.0001) return String.valueOf((long) Math.rint(v));
        return String.valueOf(v);
    }
}
