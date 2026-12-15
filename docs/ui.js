// 界面渲染与交互
import {
  load, save, uid, todayDate, ymd, parseYmd, addDays, daysBetween, weekdayCn, weekdayNum,
  mdCn, ymdCn, hm, nowHM, toLunar, nextLunar, lunarText, monthName, dayName,
  lunarMonthDay, parseSchedule, parseCountdown
} from './core.js';

const PREF_KEY = 'do.prefs.v1';
import { APK_BASE64 } from './apkdata.js';

let prefs = { theme: 'native', accent: '#2F6355', card: 0, bg: '', bgX: 50, bgY: 50, bgZoom: 1, bgScroll: false };
try { prefs = Object.assign(prefs, JSON.parse(localStorage.getItem(PREF_KEY) || '{}')); } catch (e) {}
function savePrefs() { try { localStorage.setItem(PREF_KEY, JSON.stringify(prefs)); } catch (e) {} }

let data = load();
let tab = 0;
let showAll = false;
const TITLES = ['首页', '日程', '倒数日', '设置'];

const $ = function (sel) { return document.querySelector(sel); };

function esc(s) {
  return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) {
    return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c];
  });
}

const CARD_NAMES = ['液态玻璃', '描边卡片', '柔白卡片', '宣纸', '极简', '浮影'];

function applyPrefs() {
  document.body.className = (prefs.theme === 'glass' ? 'glass' : 'native') + ' card-' + (prefs.card || 0) + (prefs.bg ? ' has-bg' : '');
  document.documentElement.style.setProperty('--accent', prefs.accent);
  const x = (prefs.bgX == null ? 50 : prefs.bgX) + '%';
  const y = (prefs.bgY == null ? 50 : prefs.bgY) + '%';
  document.body.classList.toggle('has-bg', !!prefs.bg && !prefs.bgScroll);
  document.body.classList.toggle('bgscroll', !!prefs.bg && !!prefs.bgScroll);
  document.documentElement.style.setProperty('--bgimg', prefs.bg ? 'url("' + prefs.bg + '")' : 'none');
  document.documentElement.style.setProperty('--bgx', x);
  document.documentElement.style.setProperty('--bgy', y);
  const img = document.getElementById('bgimg');
  if (img) {
    img.style.backgroundImage = prefs.bg ? 'url("' + prefs.bg + '")' : 'none';
    img.style.backgroundPosition = x + ' ' + y;
    img.style.transformOrigin = x + ' ' + y;
    img.style.transform = 'scale(' + (prefs.bgZoom || 1) + ')';
  }
}

// ---------- 日程 ----------
function occursOn(s, day) {
  if (s.repeat === 'weekly') return (s.weekdays || []).indexOf(weekdayNum(day)) >= 0;
  const d = parseYmd(s.date);
  return !!d && ymd(d) === ymd(day);
}

function startOf(s) { return hm(s.start) || '09:00'; }

function occurrences(days) {
  const today = todayDate();
  const out = [];
  for (let i = 0; i < days; i++) {
    const day = addDays(today, i);
    data.schedules.forEach(function (s) {
      if (occursOn(s, day)) out.push({ s: s, day: day });
    });
  }
  out.sort(function (a, b) {
    const da = a.day.getTime() - b.day.getTime();
    if (da !== 0) return da;
    return startOf(a.s).localeCompare(startOf(b.s));
  });
  return out;
}

function isDone(s, day) { return (s.done || {})[ymd(day)] === true; }
function setDone(s, day, v) {
  s.done = s.done || {};
  if (v) s.done[ymd(day)] = true; else delete s.done[ymd(day)];
}

function metaOf(s) {
  let m;
  if (s.repeat === 'weekly' && s.weekdays && s.weekdays.length) {
    const chars = ['一', '二', '三', '四', '五', '六', '日'];
    m = '每周' + s.weekdays.slice().sort(function (a, b) { return a - b; })
      .map(function (w) { return chars[w - 1]; }).join('');
  } else {
    m = '只这一次';
  }
  if (s.remind) m += ' · 提醒';
  return m;
}

// ---------- 倒数日 ----------
function effectiveDate(c) {
  if (c.lunar) return nextLunar(c.lm, c.ld, todayDate());
  const d = parseYmd(c.date);
  if (!d) return null;
  if (!c.yearly) return d;
  const today = todayDate();
  let cand = new Date(today.getFullYear(), d.getMonth(), d.getDate());
  if (cand < today) cand = new Date(today.getFullYear() + 1, d.getMonth(), d.getDate());
  return cand;
}

function daysOf(c) {
  const e = effectiveDate(c);
  return e ? daysBetween(todayDate(), e) : null;
}

// ---------- 渲染 ----------
function render() {
  const activeBefore = document.getElementById('p' + tab);
  const keepScroll = activeBefore ? activeBefore.scrollTop : 0;
  const pages = [
    renderHome(),
    showAll ? renderAllSchedule() : renderSchedule(),
    renderCountdown(),
    renderSettings()
  ];
  for (let i = 0; i < 4; i++) document.getElementById('p' + i).innerHTML = pages[i];
  if (keepScroll) {
    const now = document.getElementById('p' + tab);
    if (now) now.scrollTop = keepScroll;
  }
  paintNav();
  bind();
}

function paintNav() {
  const navs = document.querySelectorAll('#nav button');
  for (let i = 0; i < navs.length; i++) navs[i].className = i === tab ? 'on' : '';
  document.getElementById('title').textContent = TITLES[tab];
  document.getElementById('fab').style.display = tab === 3 ? 'none' : 'block';
}

function go(i, smooth) {
  tab = Math.max(0, Math.min(3, i));
  paintNav();
  const pager = document.getElementById('pager');
  const track = document.getElementById('track');
  if (!pager || !track) return;
  const w = pager.clientWidth || window.innerWidth || 390;
  track.style.transition = smooth
    ? 'transform 190ms cubic-bezier(.22,.8,.24,1)'
    : 'none';
  track.style.transform = 'translate3d(' + (-tab * w) + 'px,0,0)';
}

function card(title, right, body) {
  return '<section class="card"><div class="card-head"><h2>' + title + '</h2><span>' + (right || '') + '</span></div>' + body + '</section>';
}

function renderHome() {
  const today = todayDate();
  const list = occurrences(1);
  const now = nowHM();
  let rows = '';
  if (!list.length) {
    rows = '<p class="empty">今天还没有安排<br><span>点右下角钢笔添加</span></p>';
  } else {
    list.forEach(function (o) {
      const done = isDone(o.s, o.day);
      const running = !done && startOf(o.s) <= now && now < (hm(o.s.end) || '23:59');
      rows += rowHtml(o.s, o.day, running, done);
    });
  }

  const goals = data.goals.slice().sort(function (a, b) { return pct(b) - pct(a); }).slice(0, 3);
  let goalHtml = '';
  if (goals.length) {
    goalHtml = goals.map(function (g) {
      return '<div class="goal"><div class="goal-top"><b>' + esc(g.title) + '</b><span>' +
        num(g.current) + ' / ' + num(g.target) + (g.unit ? ' ' + esc(g.unit) : '') + '</span></div>' +
        '<div class="bar"><i style="width:' + pct(g) + '%"></i></div></div>';
    }).join('');
  }

  const cd = nearestCountdown();
  let cdHtml = '<p class="empty">还没有倒数日</p>';
  if (cd) {
    const d = daysOf(cd);
    cdHtml = '<div class="cd"><div class="cd-num">' + Math.abs(d) + '<small>' + (d < 0 ? '天前' : '天后') + '</small></div>' +
      '<div class="cd-body"><b>' + esc(cd.title) + '</b><span>' +
      (cd.lunar ? '每年农历' + lunarMonthDay(cd.lm, cd.ld) : (cd.yearly ? '每年 ' + mdCn(parseYmd(cd.date)) : ymdCn(parseYmd(cd.date)))) +
      '</span></div></div>';
  }

  return '<div class="head"><h1>' + (today.getMonth() + 1) + '月' + today.getDate() + '日</h1>' +
    '<p>' + weekdayCn(today) + ' · ' + now + ' · ' + lunarText(today) + '</p></div>' +
    flashCard() +
    card('今日安排', list.length + ' 件', rows) +
    (goalHtml ? card('最近目标', '', goalHtml) : '') +
    card('倒数日', '<a href="#" data-go="2">全部 ›</a>', cdHtml);
}

function flashTime(at) {
  if (!at) return '';
  const diff = Date.now() - at;
  if (diff < 60000) return '刚刚';
  if (diff < 3600000) return Math.floor(diff / 60000) + ' 分钟前';
  if (diff < 86400000) return Math.floor(diff / 3600000) + ' 小时前';
  if (diff < 172800000) return '昨天';
  const d = new Date(at);
  return (d.getMonth() + 1) + '月' + d.getDate() + '日';
}

function flashCard() {
  const list = (data.flashes || []).slice().sort(function (a, b) { return b.at - a.at; });
  const recent = list.slice(0, 2);
  let rows = '';
  recent.forEach(function (f) {
    rows += '<div class="flash" data-flash="' + f.id + '"><b>' + esc(f.text) + '</b><span>' + flashTime(f.at) + '</span></div>';
  });
  return '<section class="card"><div class="card-head"><h2>灵光一现</h2><span>' +
    (list.length ? '<a href="#" data-flashall="1">全部 ' + list.length + ' 条 ›</a>' : '') + '</span></div>' +
    '<div class="flash-add"><input id="flash-in" placeholder="想到什么，随手记下…">' +
    '<button id="flash-add" type="button">记下</button></div>' + rows + '</section>';
}

function addFlash() {
  const input = document.getElementById('flash-in');
  if (!input) return;
  const text = input.value.trim();
  if (!text) return;
  data.flashes = data.flashes || [];
  data.flashes.push({ id: uid(), text: text, at: Date.now() });
  if (data.flashes.length > 300) data.flashes.shift();
  save(data);
  render();
}

function flashDetail(id) {
  const f = (data.flashes || []).filter(function (x) { return x.id === id; })[0];
  if (!f) return;
  const dlg = document.getElementById('dlg');
  dlg.innerHTML =
    '<div class="dlg-body">' +
    '<div class="flash-time">' + flashTime(f.at) + '</div>' +
    '<div class="flash-full" id="f-view">' + esc(f.text) + '</div>' +
    '<div class="flash-hint">双击文字可修改</div>' +
    '</div>' +
    '<div class="dlg-actions">' +
    '<button class="danger" data-del>删除</button>' +
    '<button class="ghost" data-close>关闭</button>' +
    '</div>';
  dlg.showModal();
  dlg.querySelector('[data-close]').onclick = function () { dlg.close(); };
  dlg.querySelector('[data-del]').onclick = function () {
    data.flashes = (data.flashes || []).filter(function (x) { return x.id !== id; });
    save(data); dlg.close(); render();
  };

  const view = dlg.querySelector('#f-view');
  function openEdit() {
    dlg.close();
    flashEdit(f);
  }
  view.addEventListener('dblclick', openEdit);
  let lastTap = 0;
  view.addEventListener('touchend', function (ev) {
    const now = Date.now();
    if (now - lastTap < 320) {
      ev.preventDefault();
      lastTap = 0;
      openEdit();
    } else {
      lastTap = now;
    }
  }, { passive: false });
}

function flashEdit(f) {
  dialog('<textarea id="f-flash" rows="6">' + esc(f.text) + '</textarea>' +
    '<p class="flash-hint" style="margin-top:6px">改完点保存</p>',
    function (dlg) {
      const t = dlg.querySelector('#f-flash').value.trim();
      if (!t) { alert('内容不能为空'); return false; }
      f.text = t;
      save(data); render();
    }, '保存');
}

function flashAll() {
  const list = (data.flashes || []).slice().sort(function (a, b) { return b.at - a.at; });
  const items = list.map(function (f) {
    const t = f.text.length > 40 ? f.text.slice(0, 40) + '…' : f.text;
    return '<button class="item" data-flashopen="' + f.id + '">' + esc(t) + '<small style="color:var(--muted);margin-left:8px">' + flashTime(f.at) + '</small></button>';
  }).join('');
  const dlg = document.getElementById('dlg');
  dlg.innerHTML = '<div class="dlg-body menu">' + items + '</div><div class="dlg-actions"><button class="ghost" data-close>关闭</button></div>';
  dlg.showModal();
  dlg.querySelector('[data-close]').onclick = function () { dlg.close(); };
  dlg.querySelectorAll('[data-flashopen]').forEach(function (b) {
    b.onclick = function () {
      const id = b.getAttribute('data-flashopen');
      dlg.close();
      flashDetail(id);
    };
  });
}

function num(v) {
  v = Number(v || 0);
  return v === Math.round(v) ? String(Math.round(v)) : String(Math.round(v * 10) / 10);
}

function pct(g) {
  if (!g.target || g.target <= 0) return 0;
  return Math.max(0, Math.min(100, Math.round(g.current / g.target * 100)));
}

function rowHtml(s, day, running, done) {
  const meta = metaOf(s);
  return '<div class="row' + (running ? ' running' : '') + '" data-sched="' + s.id + '" data-day="' + ymd(day) + '">' +
    '<div class="time"><b>' + startOf(s) + '</b><span>' + (hm(s.end) || '') + '</span></div>' +
    '<div class="mid"><b class="' + (done ? 'done' : '') + '">' + esc(s.title) + '</b><span>' + esc(meta) + '</span></div>' +
    '<button class="check' + (done ? ' on' : '') + '" data-check="' + s.id + '" data-day="' + ymd(day) + '"></button>' +
    '</div>';
}

function dayLabel(d) {
  const today = todayDate();
  const md = (d.getMonth() + 1) + '.' + d.getDate();
  if (ymd(d) === ymd(today)) return '今天 ' + md;
  if (ymd(d) === ymd(addDays(today, 1))) return '明天 ' + md;
  return weekdayCn(d) + ' ' + md;
}

function renderSchedule() {
  const head = '<div class="card-head"><h2>近期安排</h2><span><a href="#" data-all="1">全部 ›</a></span></div>';
  const list = occurrences(8);
  if (!list.length) return head + '<section class="card"><p class="empty">接下来没有安排</p></section>';
  let html = head;
  let current = null;
  list.forEach(function (o) {
    const key = ymd(o.day);
    if (key !== current) {
      if (current !== null) html += '</div></section>';
      current = key;
      html += '<section class="card"><div class="day">' + dayLabel(o.day) + '</div><div class="rows">';
    }
    html += rowHtml(o.s, o.day, false, isDone(o.s, o.day));
  });
  if (current !== null) html += '</div></section>';
  return html;
}

function renderAllSchedule() {
  const rows = data.schedules.map(function (s) {
    const next = nextDateOf(s);
    let when = s.repeat === 'weekly' ? metaOf(s).replace(' · 提醒', '') : '只这一次';
    when += ' · ' + startOf(s) + (hm(s.end) ? '–' + hm(s.end) : '');
    if (next) when += next < todayDate() ? ' · 已过 ' + mdCn(next) : (ymd(next) === ymd(todayDate()) ? ' · 今天' : ' · 下次 ' + mdCn(next));
    return '<div class="row plain" data-sched="' + s.id + '"><div class="mid"><b>' + esc(s.title) + '</b><span>' + esc(when) + '</span></div></div>';
  }).join('');
  return '<div class="card-head"><h2>全部日程</h2><span><a href="#" data-all="0">返回 ›</a></span></div>' +
    '<section class="card">' + (rows || '<p class="empty">还没有日程</p>') + '</section>';
}

function nextDateOf(s) {
  if (s.repeat === 'weekly') {
    const today = todayDate();
    for (let i = 0; i < 7; i++) {
      const d = addDays(today, i);
      if ((s.weekdays || []).indexOf(weekdayNum(d)) >= 0) return d;
    }
    return null;
  }
  return parseYmd(s.date);
}

function nearestCountdown() {
  const today = todayDate();
  let best = null, bestDays = null;
  data.countdowns.forEach(function (c) {
    const d = daysOf(c);
    if (d == null) return;
    if (d >= 0 && (bestDays == null || d < bestDays)) { best = c; bestDays = d; }
  });
  if (best) return best;
  let past = null, pastDays = null;
  data.countdowns.forEach(function (c) {
    const d = daysOf(c);
    if (d != null && d < 0 && (pastDays == null || -d < pastDays)) { past = c; pastDays = -d; }
  });
  return past;
}

function renderCountdown() {
  const today = todayDate();
  const future = [], past = [];
  data.countdowns.forEach(function (c) {
    const d = daysOf(c);
    if (d == null) return;
    (d >= 0 ? future : past).push({ c: c, d: d });
  });
  future.sort(function (a, b) { return a.d - b.d; });
  past.sort(function (a, b) { return b.d - a.d; });

  function row(c, d) {
    const over = d < 0;
    let sub;
    if (d === 0) sub = '就是今天';
    else if (over) sub = '已经过去 ' + Math.abs(d) + ' 天';
    else sub = '还剩 ' + d + ' 天';
    if (c.lunar) sub += ' · 每年农历' + lunarMonthDay(c.lm, c.ld);
    else if (c.yearly) sub += ' · 每年 ' + mdCn(parseYmd(c.date));
    else sub += ' · ' + ymdCn(parseYmd(c.date));
    return '<div class="row plain" data-cd="' + c.id + '"><div class="cd-num small">' + Math.abs(d) + '<small>天</small></div>' +
      '<div class="mid"><b>' + esc(c.title) + '</b><span>' + sub + '</span></div></div>';
  }

  return '<div class="sub">还在前面</div><section class="card">' +
    (future.length ? future.map(function (x) { return row(x.c, x.d); }).join('') : '<p class="empty">还没有要等的日子</p>') +
    '</section>' +
    (past.length ? '<div class="sub">已经过去</div><section class="card">' + past.map(function (x) { return row(x.c, x.d); }).join('') + '</section>' : '');
}

function renderSettings() {
  function item(title, sub, action) {
    return '<div class="set" data-act="' + action + '"><b>' + title + '</b><span>' + sub + '</span></div>';
  }
  function apkItem() {
    return '<div class="set set-link" data-act="apk">' +
      '<b>安卓安装包</b><span>最新版 · 点这里下载（离线也能下）</span></div>';
  }
  return '<div class="sub">外观</div><section class="card">' +
    item('主题', prefs.theme === 'glass' ? '液态玻璃' : '原生界面', 'theme') +
    item('主题颜色', accentName(), 'accent') +
    item('背景图片', prefs.bg ? '已自定义（点这里换）' : '默认', 'bg') +
    item('卡片样式', CARD_NAMES[prefs.card || 0], 'card') + '</section>' +
    '<div class="sub">数据</div><section class="card">' +
    item('导出备份', '存成文件', 'export') +
    item('导入备份', '从文件恢复', 'import') +
    item('导出到系统日历', '生成 .ics，用苹果日历打开', 'ics') +
    apkItem() + '</section>' +
    '<div class="sub">其他</div><section class="card">' +
    item('关于 DO', 'DayOrder · 日子有序 · 不联网', 'about') + '</section>';
}

const ACCENTS = [
  ['松绿', '#2F6355'], ['靛蓝', '#35506B'], ['玫瑰', '#A84A5E'],
  ['赭石', '#9A6B3F'], ['紫檀', '#6B4E8E'], ['石墨', '#3C4046']
];

function accentName() {
  for (const a of ACCENTS) if (a[1].toLowerCase() === String(prefs.accent).toLowerCase()) return a[0];
  return '松绿';
}

// ---------- 弹窗 ----------
function dialog(html, onOk, okText, after, onDelete) {
  const dlg = document.getElementById('dlg');
  dlg.innerHTML = '<div class="dlg-body">' + html + '</div>' +
    '<div class="dlg-actions">' +
    (onDelete ? '<button class="danger" data-del>删除</button>' : '') +
    '<button class="ghost" data-close>取消</button>' +
    '<button class="primary" data-ok>' + (okText || '保存') + '</button></div>';
  dlg.showModal();
  dlg.querySelector('[data-close]').onclick = function () { dlg.close(); };
  if (onDelete) {
    dlg.querySelector('[data-del]').onclick = function () {
      onDelete(dlg);
      dlg.close();
    };
  }
  dlg.querySelector('[data-ok]').onclick = function () {
    if (onOk && onOk(dlg) === false) return;
    dlg.close();
  };
  if (after) after(dlg);
}

function findSched(id) {
  return data.schedules.filter(function (x) { return x.id === id; })[0];
}
function findCd(id) {
  return data.countdowns.filter(function (x) { return x.id === id; })[0];
}

function newSchedule(day) {
  return { id: uid(), title: '', repeat: 'once', date: ymd(day || todayDate()),
    start: '09:00', end: '10:00', remind: true, weekdays: [], done: {} };
}

// ---------- 添加菜单 ----------
function addMenu() {
  const items = tab === 2
    ? [['一句话记倒数日', 'text-cd'], ['手动添加倒数日', 'new-cd']]
    : (tab === 1
      ? [['一句话记日程', 'text-sched'], ['手动添加日程', 'new-sched']]
      : [['一句话记日程', 'text-sched'], ['手动添加日程', 'new-sched'],
         ['一句话记倒数日', 'text-cd'], ['手动添加倒数日', 'new-cd'], ['添加目标', 'new-goal']]);
  const html = items.map(function (it) {
    return '<button class="item" data-pick="' + it[1] + '">' + it[0] + '</button>';
  }).join('');
  const dlg = document.getElementById('dlg');
  dlg.innerHTML = '<div class="dlg-body menu">' + html + '</div>' +
    '<div class="dlg-actions"><button class="ghost" data-close>取消</button></div>';
  dlg.showModal();
  dlg.querySelector('[data-close]').onclick = function () { dlg.close(); };
  dlg.querySelectorAll('[data-pick]').forEach(function (b) {
    b.onclick = function () {
      dlg.close();
      const pick = b.getAttribute('data-pick');
      if (pick === 'text-sched') textSchedule();
      else if (pick === 'text-cd') textCountdown();
      else if (pick === 'new-cd') editCountdown(null);
      else if (pick === 'new-goal') editGoal();
      else editSchedule(null, todayDate());
    };
  });
}

// ---------- 一句话 ----------
function textSchedule() {
  dialog('<textarea id="f-text" rows="3" placeholder="例如：明天下午3点开会 1小时"></textarea>',
    function (dlg) {
      const text = dlg.querySelector('#f-text').value;
      const p = parseSchedule(text, new Date());
      if (!p) { alert('没认出时间，换个说法试试'); return false; }
      const draft = { id: uid(), title: p.title, repeat: p.weekly ? 'weekly' : 'once',
        date: p.weekly ? '' : ymd(p.date), start: p.start, end: p.end, remind: true,
        weekdays: p.weekdays || [], done: {} };
      setTimeout(function () { editScheduleDraft(draft); }, 50);
    }, '识别');
}

function textCountdown() {
  dialog('<textarea id="f-text" rows="3" placeholder="例如：十月初四纪念日 / 中秋 / 2027年1月10日"></textarea>',
    function (dlg) {
      const text = dlg.querySelector('#f-text').value;
      const p = parseCountdown(text);
      if (!p) { alert('没认出日期，换个说法试试'); return false; }
      const draft = { id: uid(), title: p.title, date: ymd(p.date), yearly: p.yearly,
        lunar: p.lunar, lm: p.lm || 1, ld: p.ld || 1 };
      setTimeout(function () { editCountdownDraft(draft); }, 50);
    }, '识别');
}

// ---------- 日程编辑 ----------
function editSchedule(id, day) {
  const s = id ? findSched(id) : newSchedule(day);
  editScheduleDraft(s);
}

function editScheduleDraft(s) {
  const isNew = !findSched(s.id);
  const weekly = s.repeat === 'weekly';
  const chars = ['一', '二', '三', '四', '五', '六', '日'];
  const chips = [1, 2, 3, 4, 5, 6, 7].map(function (w) {
    const on = (s.weekdays || []).indexOf(w) >= 0;
    return '<button class="chip' + (on ? ' on' : '') + '" data-w="' + w + '">' + chars[w - 1] + '</button>';
  }).join('');
  const html =
    '<input id="f-title" placeholder="做什么" value="' + esc(s.title) + '">' +
    '<label class="line"><input type="checkbox" id="f-weekly"' + (weekly ? ' checked' : '') + '> 每周重复</label>' +
    '<div id="f-chips" class="chips' + (weekly ? '' : ' hide') + '">' + chips + '</div>' +
    '<label class="line' + (weekly ? ' hide' : '') + '" id="f-date-row">日期 ' +
      '<input type="date" id="f-date" value="' + esc(s.date || ymd(todayDate())) + '"></label>' +
    '<div class="line-two"><label>开始 <input type="time" id="f-start" value="' + esc(hm(s.start) || '09:00') + '"></label>' +
    '<label>结束 <input type="time" id="f-end" value="' + esc(hm(s.end) || '10:00') + '"></label></div>' +
    '<label class="line"><input type="checkbox" id="f-remind"' + (s.remind || weekly ? ' checked' : '') + '> 到点提醒</label>';

  dialog(html, function (dlg) {
    const title = dlg.querySelector('#f-title').value.trim();
    if (!title) { alert('给它起个名字'); return false; }
    s.title = title;
    s.remind = dlg.querySelector('#f-remind').checked;
    const wk = dlg.querySelector('#f-weekly').checked;
    if (wk) {
      const on = [];
      dlg.querySelectorAll('#f-chips .chip.on').forEach(function (b) { on.push(+b.getAttribute('data-w')); });
      if (!on.length) { alert('至少选一个星期几'); return false; }
      s.repeat = 'weekly'; s.weekdays = on; s.date = '';
    } else {
      s.repeat = 'once';
      s.date = dlg.querySelector('#f-date').value;
      if (!s.date) { alert('选个日期'); return false; }
    }
    s.start = dlg.querySelector('#f-start').value || '09:00';
    s.end = dlg.querySelector('#f-end').value || s.start;
    if (isNew) data.schedules.push(s);
    save(data);
    render();
  }, '保存', function (dlg) {
    dlg.querySelector('#f-weekly').onchange = function () {
      const on = this.checked;
      dlg.querySelector('#f-chips').classList.toggle('hide', !on);
      dlg.querySelector('#f-date-row').classList.toggle('hide', on);
    };
    dlg.querySelectorAll('#f-chips .chip').forEach(function (b) {
      b.onclick = function () { b.classList.toggle('on'); };
    });
  }, isNew ? null : function () {
    if (!confirm('删除这条日程？')) return;
    data.schedules = data.schedules.filter(function (x) { return x.id !== s.id; });
    save(data); render();
  });
}

// ---------- 倒数日编辑 ----------
function editCountdown(id) {
  const c = id ? findCd(id) : { id: uid(), title: '', date: ymd(todayDate()), yearly: false, lunar: false, lm: 1, ld: 1 };
  editCountdownDraft(c);
}

function editCountdownDraft(c) {
  const isNew = !findCd(c.id);
  const months = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12].map(function (m) {
    return '<option value="' + m + '"' + (c.lm === m ? ' selected' : '') + '>' + monthName(m) + '</option>';
  }).join('');
  const days = [];
  for (let d = 1; d <= 30; d++) days.push('<option value="' + d + '"' + (c.ld === d ? ' selected' : '') + '>' + dayName(d) + '</option>');
  const html =
    '<input id="f-title" placeholder="什么日子" value="' + esc(c.title) + '">' +
    '<label class="line"' + (c.lunar ? ' hide' : '') + ' id="f-date-row">日期 <input type="date" id="f-date" value="' + esc(c.date || ymd(todayDate())) + '"></label>' +
    '<label class="line"><input type="checkbox" id="f-yearly"' + (c.yearly ? ' checked' : '') + '> 每年重复</label>' +
    '<label class="line"><input type="checkbox" id="f-lunar"' + (c.lunar ? ' checked' : '') + '> 按农历</label>' +
    '<div class="line-two' + (c.lunar ? '' : ' hide') + '" id="f-lunar-row"><label>农历月 <select id="f-lm">' + months + '</select></label>' +
    '<label>农历日 <select id="f-ld">' + days.join('') + '</select></label></div>';

  dialog(html, function (dlg) {
    const title = dlg.querySelector('#f-title').value.trim();
    if (!title) { alert('给它起个名字'); return false; }
    c.title = title;
    c.lunar = dlg.querySelector('#f-lunar').checked;
    c.yearly = c.lunar || dlg.querySelector('#f-yearly').checked;
    if (c.lunar) {
      c.lm = +dlg.querySelector('#f-lm').value;
      c.ld = +dlg.querySelector('#f-ld').value;
      c.date = '';
    } else {
      c.date = dlg.querySelector('#f-date').value;
      if (!c.date) { alert('选个日期'); return false; }
    }
    if (isNew) data.countdowns.push(c);
    save(data); render();
  }, '保存', function (dlg) {
    dlg.querySelector('#f-lunar').onchange = function () {
      const on = this.checked;
      dlg.querySelector('#f-lunar-row').classList.toggle('hide', !on);
      dlg.querySelector('#f-date-row').classList.toggle('hide', on);
      if (on) dlg.querySelector('#f-yearly').checked = true;
    };
  }, isNew ? null : function () {
    if (!confirm('删除这条倒数日？')) return;
    data.countdowns = data.countdowns.filter(function (x) { return x.id !== c.id; });
    save(data); render();
  });
}

// ---------- 目标 ----------
function editGoal() {
  dialog('<input id="f-title" placeholder="想做成什么">' +
    '<div class="line-two"><label>目标值 <input id="f-target" type="number" step="any" value="100"></label>' +
    '<label>当前值 <input id="f-current" type="number" step="any" value="0"></label></div>' +
    '<input id="f-unit" placeholder="单位（可空，例如 元 / 本）">',
    function (dlg) {
      const title = dlg.querySelector('#f-title').value.trim();
      if (!title) { alert('给它起个名字'); return false; }
      const target = +dlg.querySelector('#f-target').value;
      if (!(target > 0)) { alert('目标值要大于 0'); return false; }
      data.goals.push({ id: uid(), title: title, target: target,
        current: +dlg.querySelector('#f-current').value || 0,
        unit: dlg.querySelector('#f-unit').value.trim() });
      save(data); render();
    });
}

// ---------- 设置动作 ----------
function doAction(act) {
  if (act === 'about') {
    dialog('<p class="about">DO · DayOrder —— 日子有序。do 也是「去做」。</p>' +
      '<p class="about">数据只存在这台设备的浏览器里，不联网、不需要账号。</p>' +
      '<p class="about">打开 App 时首页会列出今天要做的事；重要日子可以导出到系统日历。</p>', null, '知道了');
  } else if (act === 'export') {
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
    download(blob, 'DO-backup-' + ymd(todayDate()) + '.json');
  } else if (act === 'import') {
    const input = document.createElement('input');
    input.type = 'file'; input.accept = '.json,application/json';
    input.onchange = function () {
      const f = input.files[0];
      if (!f) return;
      const reader = new FileReader();
      reader.onload = function () {
        try {
          const obj = JSON.parse(reader.result);
          if (!obj || !Array.isArray(obj.schedules)) throw new Error('bad');
          data = obj; save(data); render(); alert('已恢复');
        } catch (e) { alert('这个文件不像是 DO 的备份'); }
      };
      reader.readAsText(f);
    };
    input.click();
  } else if (act === 'apk') {
    apkDownload();
  } else if (act === 'ics') {
    download(new Blob([icsText()], { type: 'text/calendar' }), 'DO-' + ymd(todayDate()) + '.ics');
  } else if (act === 'theme') {
    dialog('<label class="line"><input type="radio" name="theme" value="native"' + (prefs.theme === 'native' ? ' checked' : '') + '> 原生界面</label>' +
      '<label class="line"><input type="radio" name="theme" value="glass"' + (prefs.theme === 'glass' ? ' checked' : '') + '> 液态玻璃</label>',
      function (dlg) {
        prefs.theme = dlg.querySelector('input[name=theme]:checked').value;
        savePrefs(); applyPrefs(); render();
      });
  } else if (act === 'bg') {
    const html =
      '<p class="about">' + (prefs.bg ? '拖动滑块选择显示位置，画面会实时变化。' : '还没有设置背景图。') + '</p>' +
      (prefs.bg ?
        '<label class="line">左右 <input type="range" id="bgx" min="0" max="100" value="' + (prefs.bgX == null ? 50 : prefs.bgX) + '"></label>' +
        '<label class="line">上下 <input type="range" id="bgy" min="0" max="100" value="' + (prefs.bgY == null ? 50 : prefs.bgY) + '"></label>' +
        '<label class="line">缩放 <input type="range" id="bgz" min="100" max="220" value="' + Math.round((prefs.bgZoom || 1) * 100) + '"></label>' +
        '<label class="line"><input type="checkbox" id="bgscroll"' + (prefs.bgScroll ? ' checked' : '') + '> 翻页时背景跟着滚动</label>' : '') +
      '<div class="line-two" style="margin-top:8px">' +
      '<button class="item" id="bgpick" style="display:block">从相册选择</button>' +
      '<button class="item" id="bgreset" style="display:block">恢复默认</button></div>';

    dialog(html, null, '关闭', function (dlg) {
      dlg.classList.add('peek');
      const x = dlg.querySelector('#bgx');
      const y = dlg.querySelector('#bgy');
      const z = dlg.querySelector('#bgz');
      function live() {
        if (x) prefs.bgX = +x.value;
        if (y) prefs.bgY = +y.value;
        if (z) prefs.bgZoom = +z.value / 100;
        savePrefs(); applyPrefs();
      }
      if (x) x.oninput = live;
      if (y) y.oninput = live;
      if (z) z.oninput = live;
      const sc = dlg.querySelector('#bgscroll');
      if (sc) sc.onchange = function () {
        prefs.bgScroll = sc.checked;
        savePrefs(); applyPrefs();
      };
      dlg.querySelector('#bgpick').onclick = function () { dlg.close(); chooseImage(); };
      dlg.querySelector('#bgreset').onclick = function () {
        prefs.bg = ''; prefs.bgX = 50; prefs.bgY = 50; prefs.bgZoom = 1;
        savePrefs(); applyPrefs(); render(); dlg.close();
      };
    });
  } else if (act === 'card') {
    const list = CARD_NAMES.map(function (n, i) {
      const on = (prefs.card || 0) === i;
      return '<button class="item" data-card="' + i + '">' + (on ? '✓ ' : '') + n + '</button>';
    }).join('');
    const dlg = document.getElementById('dlg');
    dlg.innerHTML = '<div class="dlg-body menu">' + list + '</div><div class="dlg-actions"><button class="ghost" data-close>取消</button></div>';
    dlg.showModal();
    dlg.querySelector('[data-close]').onclick = function () { dlg.close(); };
    dlg.querySelectorAll('[data-card]').forEach(function (b) {
      b.onclick = function () {
        prefs.card = +b.getAttribute('data-card');
        savePrefs(); applyPrefs(); dlg.close(); render();
      };
    });
  } else if (act === 'accent') {
    const list = ACCENTS.map(function (a) {
      return '<button class="item" data-color="' + a[1] + '"><i style="background:' + a[1] + '"></i>' + a[0] + '</button>';
    }).join('');
    const dlg = document.getElementById('dlg');
    dlg.innerHTML = '<div class="dlg-body menu">' + list + '</div><div class="dlg-actions"><button class="ghost" data-close>取消</button></div>';
    dlg.showModal();
    dlg.querySelector('[data-close]').onclick = function () { dlg.close(); };
    dlg.querySelectorAll('[data-color]').forEach(function (b) {
      b.onclick = function () {
        prefs.accent = b.getAttribute('data-color');
        savePrefs(); applyPrefs(); dlg.close(); render();
      };
    });
  }
}

function triggerAnchor(href, name) {
  const a = document.createElement('a');
  a.href = href;
  a.download = name;
  document.body.appendChild(a);
  a.click();
  setTimeout(function () { a.remove(); }, 1500);
}

/**
 * 先用服务器直链试一下：
 * - 能下（老 UA / WebView 浏览器）：直接交给浏览器下载，最稳
 * - 被拦（现代 Chrome UA 会被 surge 返回 403）：退回本地生成
 */
function apkDownload() {
  fetch('DO-latest.apk', { cache: 'no-store' }).then(function (res) {
    if (res.ok) {
      triggerAnchor('DO-latest.apk', 'DO-latest.apk');
    } else {
      downloadApk();
    }
  }).catch(function () { downloadApk(); });
}

/** 安装包直接内嵌在网页里，本地生成文件，不依赖服务器下载。 */
function downloadApk() {
  try {
    const bin = atob(APK_BASE64);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    const blob = new Blob([bytes], { type: 'application/vnd.android.package-archive' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'DO-latest.apk';
    document.body.appendChild(a);
    a.click();
    setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 2000);
  } catch (e) {
    alert('生成安装包失败：' + e.message);
  }
}

function chooseImage() {
  const input = document.createElement('input');
  input.type = 'file';
  input.accept = 'image/*';
  input.onchange = function () {
    const f = input.files[0];
    if (!f) return;
    const url = URL.createObjectURL(f);
    const img = new Image();
    img.onload = function () {
      const max = 1600;
      const scale = Math.min(1, max / Math.max(img.width, img.height));
      const cv = document.createElement('canvas');
      cv.width = Math.max(1, Math.round(img.width * scale));
      cv.height = Math.max(1, Math.round(img.height * scale));
      cv.getContext('2d').drawImage(img, 0, 0, cv.width, cv.height);
      try {
        prefs.bg = cv.toDataURL('image/jpeg', 0.82);
        savePrefs(); applyPrefs(); render();
      } catch (e) { alert('这张图片太大，换一张试试'); }
      URL.revokeObjectURL(url);
    };
    img.onerror = function () { alert('这张图片读不了'); URL.revokeObjectURL(url); };
    img.src = url;
  };
  input.click();
}

function download(blob, name) {
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = name;
  document.body.appendChild(a);
  a.click();
  setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 1000);
}

function icsText() {
  const pad = function (n) { return String(n).padStart(2, '0'); };
  function stamp(d) {
    return d.getFullYear() + pad(d.getMonth() + 1) + pad(d.getDate()) + 'T090000';
  }
  let out = ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//DO//DayOrder//CN', 'CALSCALE:GREGORIAN'];
  occurrences(30).forEach(function (o) {
    const day = o.day;
    out.push('BEGIN:VEVENT');
    out.push('UID:' + o.s.id + '-' + ymd(day) + '@do');
    out.push('DTSTAMP:' + stamp(new Date()));
    out.push('DTSTART:' + stamp(day).replace('090000', (hm(o.s.start) || '09:00').replace(':', '') + '00'));
    out.push('SUMMARY:' + (o.s.title || '日程'));
    out.push('END:VEVENT');
  });
  out.push('END:VCALENDAR');
  return out.join('\r\n');
}

// ---------- 绑定 ----------
function bind() {
  document.querySelectorAll('#pager [data-check]').forEach(function (b) {
    b.onclick = function (ev) {
      ev.stopPropagation();
      const s = findSched(b.getAttribute('data-check'));
      const day = parseYmd(b.getAttribute('data-day'));
      if (!s) return;
      setDone(s, day, !isDone(s, day));
      save(data); render();
    };
  });
  document.querySelectorAll('#pager [data-sched]').forEach(function (r) {
    r.onclick = function () { editSchedule(r.getAttribute('data-sched'), null); };
  });
  document.querySelectorAll('#pager [data-cd]').forEach(function (r) {
    r.onclick = function () { editCountdown(r.getAttribute('data-cd')); };
  });
  document.querySelectorAll('#pager [data-all]').forEach(function (a) {
    a.onclick = function (ev) { ev.preventDefault(); showAll = a.getAttribute('data-all') === '1'; render(); document.getElementById('p1').scrollTop = 0; };
  });
  document.querySelectorAll('#pager [data-go]').forEach(function (a) {
    a.onclick = function (ev) { ev.preventDefault(); tab = +a.getAttribute('data-go'); showAll = false; render(); go(tab, true); };
  });
  const flashBtn = document.getElementById('flash-add');
  if (flashBtn) flashBtn.onclick = addFlash;
  const flashIn = document.getElementById('flash-in');
  if (flashIn) {
    flashIn.addEventListener('keydown', function (ev) {
      if (ev.key === 'Enter') { ev.preventDefault(); addFlash(); }
    });
  }
  document.querySelectorAll('#pager [data-flash]').forEach(function (r) {
    r.onclick = function () { flashDetail(r.getAttribute('data-flash')); };
  });
  document.querySelectorAll('#pager [data-flashall]').forEach(function (a) {
    a.onclick = function (ev) { ev.preventDefault(); flashAll(); };
  });
  document.querySelectorAll('#pager [data-act]').forEach(function (r) {
    r.onclick = function () { doAction(r.getAttribute('data-act')); };
  });
}

// ---------- 启动 ----------
applyPrefs();
render();

document.querySelectorAll('#nav button').forEach(function (b, i) {
  b.onclick = function () { showAll = false; go(i, true); };
});
document.getElementById('fab').onclick = function () { addMenu(); };

// 横向翻页：跟手拖动、拖动时露出下一页、一次最多翻一页（对齐安卓手感）
(function () {
  const pager = document.getElementById('pager');
  const track = document.getElementById('track');
  if (!pager || !track) return;

  const COMMIT = 0.08;   // 屏宽 8% 就翻页
  const FLING = 700;     // px/s
  let sx = 0, sy = 0, startTx = 0;
  let decided = false, horiz = false, active = false;
  let lastX = 0, lastT = 0, vx = 0;

  function w() { return pager.clientWidth || window.innerWidth || 390; }

  function setX(px) {
    track.style.transition = 'none';
    track.style.transform = 'translate3d(' + px + 'px,0,0)';
  }

  pager.addEventListener('touchstart', function (e) {
    if (e.touches.length !== 1) return;
    sx = e.touches[0].clientX;
    sy = e.touches[0].clientY;
    startTx = -tab * w();
    lastX = sx;
    lastT = Date.now();
    vx = 0;
    decided = false;
    horiz = false;
    active = true;
  }, { passive: true });

  pager.addEventListener('touchmove', function (e) {
    if (!active || e.touches.length !== 1) return;
    const dx = e.touches[0].clientX - sx;
    const dy = e.touches[0].clientY - sy;
    if (!decided) {
      if (Math.abs(dx) > 8 && Math.abs(dx) > Math.abs(dy)) { decided = true; horiz = true; }
      else if (Math.abs(dy) > 22 && Math.abs(dy) > Math.abs(dx) * 1.3) { active = false; return; }
      else return;
    }
    if (!horiz) return;

    const now = Date.now();
    const dt = now - lastT;
    if (dt > 0) vx = (e.touches[0].clientX - lastX) / dt * 1000;
    lastX = e.touches[0].clientX;
    lastT = now;

    let move = dx;
    if ((tab === 0 && dx > 0) || (tab === 3 && dx < 0)) move = dx * 0.35;
    setX(startTx + move);
  }, { passive: true });

  function finish(dx) {
    if (!active) return;
    active = false;
    const width = w();
    const far = Math.abs(dx) > width * COMMIT;
    const fast = Math.abs(vx) > FLING;
    let target = tab;
    if ((far || fast) && Math.abs(dx) > 6) target = tab + (dx < 0 ? 1 : -1);
    target = Math.max(0, Math.min(3, target));
    go(target, true);
  }

  pager.addEventListener('touchend', function (e) {
    if (!active) return;
    const t = e.changedTouches && e.changedTouches[0];
    finish(t ? t.clientX - sx : 0);
  }, { passive: true });

  pager.addEventListener('touchcancel', function () {
    active = false;
    go(tab, true);
  }, { passive: true });

  window.addEventListener('resize', function () { go(tab, false); });
})();

document.getElementById('dlg').addEventListener('click', function (e) {
  if (e.target === this) this.close();
});

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('./sw.js').catch(function () {});
}
