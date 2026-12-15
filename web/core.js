// 数据、农历、中文解析 —— 与安卓版同一套规则
import { CNY, LEAP, LENS, BASE_YEAR } from './lunar.js';

export const KEY = 'do.data.v1';

export function load() {
  try {
    const raw = localStorage.getItem(KEY);
    if (raw) {
      const d = JSON.parse(raw);
      if (d && Array.isArray(d.schedules)) return d;
    }
  } catch (e) {}
  return { schedules: [], countdowns: [], goals: [] };
}

export function save(data) {
  try { localStorage.setItem(KEY, JSON.stringify(data)); } catch (e) {}
}

export function uid() {
  return Math.random().toString(36).slice(2, 10);
}

// ---------- 日期 ----------
export function todayDate() {
  const n = new Date();
  return new Date(n.getFullYear(), n.getMonth(), n.getDate());
}

export function ymd(d) {
  const y = d.getFullYear(), m = String(d.getMonth() + 1).padStart(2, '0'), day = String(d.getDate()).padStart(2, '0');
  return y + '-' + m + '-' + day;
}

export function parseYmd(s) {
  if (!s) return null;
  const p = s.split('-');
  if (p.length !== 3) return null;
  const d = new Date(+p[0], +p[1] - 1, +p[2]);
  return isNaN(d.getTime()) ? null : d;
}

export function addDays(d, n) {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + n);
}

export function daysBetween(a, b) {
  return Math.round((dateOnly(b) - dateOnly(a)) / 86400000);
}

function dateOnly(d) {
  return Date.UTC(d.getFullYear(), d.getMonth(), d.getDate());
}

export function weekdayCn(d) {
  return ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()];
}

export function weekdayNum(d) {
  return d.getDay() === 0 ? 7 : d.getDay();
}

export function mdCn(d) {
  return (d.getMonth() + 1) + '月' + d.getDate() + '日';
}

export function ymdCn(d) {
  return d.getFullYear() + '年' + (d.getMonth() + 1) + '月' + d.getDate() + '日';
}

export function hm(s) {
  return (s || '').slice(0, 5);
}

export function nowHM() {
  const n = new Date();
  return String(n.getHours()).padStart(2, '0') + ':' + String(n.getMinutes()).padStart(2, '0');
}

// ---------- 农历 ----------
const EPOCH_1901 = Math.floor(Date.UTC(1901, 0, 1) / 86400000);
const MONTH_NAMES = ['正', '二', '三', '四', '五', '六', '七', '八', '九', '十', '冬', '腊'];
const LEN_CACHE = [];

function epochDay(d) {
  return Math.floor(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86400000);
}

function lensOf(idx) {
  if (!LEN_CACHE[idx]) LEN_CACHE[idx] = LENS[idx].split(',').map(Number);
  return LEN_CACHE[idx];
}

export function toLunar(d) {
  const e = epochDay(d) - EPOCH_1901;
  if (e < CNY[0]) return null;
  let idx = 0;
  for (let i = 1; i < CNY.length; i++) {
    if (CNY[i] <= e) idx = i; else break;
  }
  let offset = e - CNY[idx];
  const lens = lensOf(idx);
  const leapMonth = LEAP[idx];
  let m = 1, isLeap = false;
  for (let i = 0; i < lens.length; i++) {
    if (offset < lens[i]) return [BASE_YEAR + idx, m, offset + 1, isLeap ? 1 : 0];
    offset -= lens[i];
    if (!isLeap && leapMonth > 0 && m === leapMonth) isLeap = true;
    else if (isLeap) { isLeap = false; m++; }
    else m++;
  }
  return null;
}

export function lunarToSolar(ly, month, day) {
  if (ly < BASE_YEAR || ly >= BASE_YEAR + CNY.length) return null;
  if (month < 1 || month > 12 || day < 1 || day > 30) return null;
  const idx = ly - BASE_YEAR;
  const lens = lensOf(idx);
  const leapMonth = LEAP[idx];
  let acc = CNY[idx], m = 1, isLeap = false;
  for (let i = 0; i < lens.length; i++) {
    if (m === month && !isLeap) {
      const dd = Math.min(day, lens[i]);
      return new Date(1901, 0, 1 + acc + dd - 1);
    }
    acc += lens[i];
    if (!isLeap && leapMonth > 0 && m === leapMonth) isLeap = true;
    else if (isLeap) { isLeap = false; m++; }
    else m++;
  }
  return null;
}

export function nextLunar(month, day, today) {
  const cur = toLunar(today);
  const startYear = cur ? cur[0] : today.getFullYear();
  for (let y = startYear; y <= startYear + 3; y++) {
    const d = lunarToSolar(y, month, day);
    if (d && dateOnly(d) >= dateOnly(today)) return d;
  }
  return null;
}

export function monthName(m) { return (m >= 1 && m <= 12 ? MONTH_NAMES[m - 1] : '?') + '月'; }

export function dayName(d) {
  if (d < 1 || d > 30) return '?';
  if (d === 10) return '初十';
  if (d === 20) return '二十';
  if (d === 30) return '三十';
  const tens = ['初', '十', '廿'];
  const units = ['一', '二', '三', '四', '五', '六', '七', '八', '九', '十'];
  return tens[Math.floor((d - 1) / 10)] + units[(d - 1) % 10];
}

export function lunarText(d) {
  const l = toLunar(d);
  if (!l) return '';
  return '农历' + (l[3] ? '闰' : '') + monthName(l[1]) + dayName(l[2]);
}

export function lunarMonthDay(m, d) { return monthName(m) + dayName(d); }

// ---------- 中文数字 ----------
const CN_DIGIT = { '零': 0, '〇': 0, '一': 1, '二': 2, '两': 2, '三': 3, '四': 4, '五': 5, '六': 6, '七': 7, '八': 8, '九': 9 };

export function cnNum(s) {
  if (!s) return -1;
  if (/^\d+$/.test(s)) return parseInt(s, 10);
  let total = 0, cur = 0, hasTen = false;
  for (const ch of s) {
    if (ch === '十') { if (cur === 0) cur = 1; total += cur * 10; cur = 0; hasTen = true; }
    else if (ch in CN_DIGIT) cur = CN_DIGIT[ch];
    else return -1;
  }
  return hasTen ? total + cur : cur;
}

const NUM = '[0-9一二三四五六七八九十两]{1,3}';
const PERIOD = '(上午|早上|早晨|凌晨|中午|下午|午后|傍晚|晚上|夜里|夜|晚)?';

export function defaultStartByWord(text) {
  if (/清晨|早上|上午/.test(text)) return '08:00';
  if (/中午/.test(text)) return '12:00';
  if (/午后|下午/.test(text)) return '14:00';
  if (/傍晚/.test(text)) return '18:00';
  if (/晚上|夜里|晚/.test(text)) return '19:00';
  if (/早/.test(text)) return '08:00';
  return '09:00';
}

function applyPeriod(p, h, mi) {
  if (!p) return [h, mi];
  if (['下午', '午后', '傍晚', '晚上', '夜里', '夜', '晚'].includes(p)) { if (h < 12) h += 12; }
  else if (p === '中午') { if (h <= 10) h += 12; }
  else if (p === '凌晨') { if (h === 12) h = 0; }
  else { if (h === 12) h = 0; }
  return [h % 24, mi];
}

function two(n) { return String(n).padStart(2, '0'); }

// ---------- 一句话 → 日程 ----------
export function parseSchedule(text, now, todayOverride) {
  const today = todayOverride || todayDate();
  const cur = now || new Date();
  let s = String(text || '').trim().replace('：', ':');
  if (!s) return null;
  let used = new Array(s.length).fill(false);
  const mark = (a, b) => { for (let i = a; i < b; i++) used[i] = true; };
  const freeAt = (a, b) => { for (let i = a; i < b; i++) if (used[i]) return false; return true; };

  const out = { title: '', date: null, start: null, end: null, weekly: false, weekdays: [], hasDate: false, hasTime: false };

  // 每周X
  let m = new RegExp('每(?:个|一)?(?:周|星期|礼拜)\\s*([一二三四五六日天1-7])?').exec(s);
  if (m) {
    mark(m.index, m.index + m[0].length);
    out.weekly = true; out.hasDate = true;
    out.weekdays.push(m[1] ? weekdayFromCn(m[1]) : weekdayNum(today));
  }

  if (!out.hasDate) {
    m = new RegExp('(下下|下|这|本)?\\s*(?:周|星期|礼拜)\\s*([一二三四五六日天1-7])').exec(s);
    if (m && freeAt(m.index, m.index + m[0].length)) {
      const wd = weekdayFromCn(m[2]);
      if (wd > 0) {
        mark(m.index, m.index + m[0].length);
        const monday = mondayOf(today);
        if (m[1] === '下') out.date = addDays(monday, 7 + wd - 1);
        else if (m[1] === '下下') out.date = addDays(monday, 14 + wd - 1);
        else out.date = addDays(today, (wd - weekdayNum(today) + 7) % 7);
        out.hasDate = true;
      }
    }
  }

  if (!out.hasDate) {
    const nw = /(下下|下)\s*(?:周|星期|礼拜)(?![一二三四五六日天1-7])/.exec(s);
    if (nw && freeAt(nw.index, nw.index + nw[0].length)) {
      mark(nw.index, nw.index + nw[0].length);
      const monday = mondayOf(today);
      out.date = addDays(monday, nw[1] === '下下' ? 14 : 7);
      out.hasDate = true;
    }
  }

  if (!out.hasDate) {
    const rel = [['大后天', 3, null], ['大后日', 3, null], ['大后儿', 3, null],
      ['后天', 2, null], ['后日', 2, null], ['后儿', 2, null], ['后天儿', 2, null],
      ['明天', 1, null], ['明日', 1, null], ['明儿', 1, null], ['明儿个', 1, null], ['明天儿', 1, null],
      ['明早', 1, '上午'], ['明早儿', 1, '上午'], ['明儿早', 1, '上午'], ['明晨', 1, '上午'],
      ['明晚', 1, '晚上'], ['明晚儿', 1, '晚上'], ['明儿晚', 1, '晚上'], ['明夜', 1, '晚上'],
      ['今晚', 0, '晚上'], ['今晚儿', 0, '晚上'], ['今夜', 0, '晚上'],
      ['今早', 0, '上午'], ['今早儿', 0, '上午'], ['今儿早', 0, '上午'], ['今晨', 0, '上午'],
      ['今天', 0, null], ['今日', 0, null], ['今儿', 0, null], ['今儿个', 0, null]]
      .sort(function (a, b) { return b[0].length - a[0].length; });
    for (const [word, delta, period] of rel) {
      const i = s.indexOf(word);
      if (i >= 0 && freeAt(i, i + word.length)) {
        mark(i, i + word.length);
        out.date = addDays(today, delta);
        out.hasDate = true;
        out.impliedPeriod = period;
        break;
      }
    }
  }

  if (!out.hasDate) {
    m = new RegExp('(?:(\\d{4})\\s*年)?\\s*(' + NUM + ')\\s*月\\s*(' + NUM + ')\\s*[日号]?').exec(s);
    if (m && freeAt(m.index, m.index + m[0].length)) {
      const month = cnNum(m[2]), day = cnNum(m[3]);
      if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
        let y = m[1] ? +m[1] : today.getFullYear();
        let d = safeDate(y, month, day);
        if (!m[1] && d < todayDate()) { d = safeDate(y + 1, month, day); }
        mark(m.index, m.index + m[0].length);
        out.date = d; out.hasDate = true;
      }
    }
    if (!out.hasDate) {
      m = /(?<!\d)(\d{1,2})\s*[-/]\s*(\d{1,2})(?!\d)/.exec(s);
      if (m && freeAt(m.index, m.index + m[0].length)) {
        const month = +m[1], day = +m[2];
        if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
          let d = safeDate(today.getFullYear(), month, day);
          if (d < todayDate()) d = safeDate(today.getFullYear() + 1, month, day);
          mark(m.index, m.index + m[0].length);
          out.date = d; out.hasDate = true;
        }
      }
    }
  }

  // 时间
  let tm = new RegExp(PERIOD + '\\s*(' + NUM + ')\\s*[:]\\s*(\\d{1,2})').exec(s);
  if (tm && freeAt(tm.index, tm.index + tm[0].length)) {
    const h = cnNum(tm[2]), mi = +tm[3];
    if (h >= 0 && h <= 23 && mi <= 59) {
      mark(tm.index, tm.index + tm[0].length);
      const [hh, mm] = applyPeriod(tm[1] || out.impliedPeriod, h, mi);
      out.start = two(hh) + ':' + two(mm); out.hasTime = true;
    }
  }
  if (!out.hasTime) {
    tm = new RegExp(PERIOD + '\\s*(' + NUM + ')\\s*点(?:\\s*(半)|(一刻)|(三刻)|\\s*(' + NUM + ')\\s*分?)?').exec(s);
    if (tm && freeAt(tm.index, tm.index + tm[0].length)) {
      const h = cnNum(tm[2]);
      let mi = 0;
      if (tm[3]) mi = 30; else if (tm[4]) mi = 15; else if (tm[5]) mi = 45;
      else if (tm[6]) mi = cnNum(tm[6]);
      if (h >= 0 && h <= 23 && mi >= 0 && mi <= 59) {
        mark(tm.index, tm.index + tm[0].length);
        const [hh, mm] = applyPeriod(tm[1] || out.impliedPeriod, h, mi);
        out.start = two(hh) + ':' + two(mm); out.hasTime = true;
      }
    }
  }

  // 时长
  let dur = 60;
  let dm = /(\d+|[一二三四五六七八九十两]+)\s*(?:个)?\s*半\s*(?:小时|钟头)/.exec(s);
  if (dm) dur = cnNum(dm[1]) * 60 + 30;
  else {
    dm = /(\d+|[一二三四五六七八九十两]+)\s*(?:个)?\s*(?:小时|钟头)/.exec(s);
    if (dm) dur = cnNum(dm[1]) * 60;
    else {
      dm = /(\d+|[一二三四五六七八九十两]+)\s*分钟/.exec(s);
      if (dm) dur = cnNum(dm[1]);
      else if (/半小时/.test(s)) dur = 30;
    }
  }

  // 只有「上午/下午/晚上」这种时段词：按该时段默认时间算今天
  if (!out.hasDate && !out.hasTime) {
    const pm = /(清晨|早上|上午|中午|下午|午后|傍晚|晚上|夜里|深夜|凌晨)/.exec(s);
    if (pm && !used[pm.index]) {
      const snap = used.slice();
      mark(pm.index, pm.index + pm[0].length);
      const rest = cleanTitle(s, used);
      const chatty = /[吗呢嘛?？]/.test(rest) || /什么|怎么|哪|啥|咋|是不是/.test(rest);
      if (rest.length >= 2 && !chatty) {
        out.start = defaultStartByWord(pm[0]);
        out.hasTime = true;
        out.hasDate = true;
        out.date = today;
        const [ph, pmin] = out.start.split(':').map(Number);
        if (ph < cur.getHours() || (ph === cur.getHours() && pmin <= cur.getMinutes())) {
          out.date = addDays(today, 1);
        }
      } else {
        for (let i = 0; i < used.length; i++) used[i] = snap[i];
      }
    }
    // 既没有日期也没有时间（或只是寒暄/问句）：不算日程
    if (!out.hasDate && !out.hasTime) return null;
  }

  const dateGiven = out.hasDate, timeGiven = out.hasTime;
  if (!dateGiven) out.date = today;
  if (!timeGiven) {
    if (out.impliedPeriod === '晚上') out.start = '19:00';
    else if (out.impliedPeriod === '上午') out.start = '08:00';
    else out.start = defaultStartByWord(s);
  } else if (!dateGiven) {
    const [h, mm] = out.start.split(':').map(Number);
    const nowH = cur.getHours(), nowM = cur.getMinutes();
    if (h < nowH || (h === nowH && mm <= nowM)) out.date = addDays(today, 1);
  }
  const [sh, sm] = out.start.split(':').map(Number);
  const endMin = sh * 60 + sm + dur;
  out.end = two(Math.floor(endMin / 60) % 24) + ':' + two(endMin % 60);

  out.title = cleanTitle(s, used) || '日程';
  out.hasDate = true; out.hasTime = true;
  return out;
}

function weekdayFromCn(c) {
  if (!c) return 0;
  if (/^[1-7]$/.test(c)) return +c;
  return { '一': 1, '二': 2, '三': 3, '四': 4, '五': 5, '六': 6, '日': 7, '天': 7 }[c] || 0;
}

function mondayOf(d) {
  const wd = weekdayNum(d);
  return addDays(d, -(wd - 1));
}

function safeDate(y, m, d) {
  const last = new Date(y, m, 0).getDate();
  return new Date(y, m - 1, Math.min(d, last));
}

function cleanTitle(s, used) {
  let out = '';
  for (let i = 0; i < s.length; i++) if (!used[i]) out += s[i];
  return out.replace(/@[^\s@]{1,24}/g, ' ').replace(/\s+/g, ' ').trim()
    .replace(/^[\s,，.。、;；:：\-—~～]+/, '').replace(/[\s,，.。、;；:：\-—~～]+$/, '');
}

// ---------- 一句话 → 倒数日 ----------
const FESTIVALS = [
  ['腊八', 12, 8], ['除夕', 12, 30], ['小年', 12, 23], ['春节', 1, 1], ['元宵', 1, 15],
  ['龙抬头', 2, 2], ['端午', 5, 5], ['七夕', 7, 7], ['中元', 7, 15], ['中秋', 8, 15], ['重阳', 9, 9]
];

const MONTHS = '(十一|十二|冬|腊|正|[一二三四五六七八九十])';
const DAYS_ANY = '(初[一二三四五六七八九十]|十[一二三四五六七八九]|二十|廿[一二三四五六七八九]|三十)';
const DAYS_LUNAR = '(初[一二三四五六七八九十]|廿[一二三四五六七八九]|三十)';

// 明确写了「农历」的，月日按农历算
const LUNAR_EXPLICIT = new RegExp('(?:农历|阴历|老历)\s*' + MONTHS + '\s*月\s*' + DAYS_ANY);
// 没写「农历」但用了只有农历才用的日（初五 / 廿三 / 三十）
const LUNAR_BARE_DAY = new RegExp(MONTHS + '\s*月\s*' + DAYS_LUNAR);
// 月份本身就是农历叫法（冬月 / 腊月 / 正月）
const LUNAR_BARE_MONTH = new RegExp('(冬|腊|正)\s*月\s*' + DAYS_ANY);
// 「农历10月4日」这种带农历字样的数字写法
const LUNAR_NUM_RE = /(?:农历|阴历|老历)\s*(\d{1,2})\s*月\s*(\d{1,2})\s*[日号]?/;

function lunarMonthOf(c) {
  if (c === '十一') return 11;
  if (c === '十二') return 12;
  const names = ['正', '二', '三', '四', '五', '六', '七', '八', '九', '十', '冬', '腊'];
  const i = names.indexOf(c);
  return i < 0 ? 0 : i + 1;
}

function lunarDayOf(s) {
  for (let d = 1; d <= 30; d++) if (dayName(d) === s) return d;
  return 0;
}

export function parseCountdown(text, todayOverride) {
  const today = todayOverride || todayDate();
  let s = String(text || '').trim();
  if (!s) return null;

  for (const [name, lm, ld] of FESTIVALS) {
    if (s.includes(name)) {
      const next = nextLunar(lm, ld, today) || today;
      let rest = s.replace(name, '');
      rest = rest.replace(LUNAR_EXPLICIT, '').replace(/农历|阴历|老历/g, '');
      rest = rest.replace(LUNAR_BARE_DAY, '').replace(LUNAR_BARE_MONTH, '').trim()
        .replace(/^[节曰日]+/, '')
        .replace(/^[\s,，.。、;；:：\-]+|[\s,，.。、;；:：\-]+$/g, '');
      return { title: rest || name, date: next, yearly: true, lunar: true, lm, ld };
    }
  }

  const numL = LUNAR_NUM_RE.exec(s);
  if (numL) {
    const month = +numL[1], day = +numL[2];
    if (month >= 1 && month <= 12 && day >= 1 && day <= 30) {
      const next = nextLunar(month, day, today) || today;
      let title = s.replace(numL[0], '').replace(/农历|阴历|老历/g, '').trim();
      return { title: title || '纪念日', date: next, yearly: true, lunar: true, lm: month, ld: day };
    }
  }

  // 农历的三种说法，按严格程度依次尝试
  const tries = [LUNAR_EXPLICIT, LUNAR_BARE_DAY, LUNAR_BARE_MONTH];
  for (const re of tries) {
    const lm = re.exec(s);
    if (!lm) continue;
    const month = lunarMonthOf(lm[1]);
    const day = lunarDayOf(lm[2]);
    if (month <= 0 || day <= 0) continue;
    const next = nextLunar(month, day, today) || today;
    let title = s.replace(lm[0], '').replace(/农历|阴历|老历/g, '').trim()
      .replace(/^[\s,，.。、;；:：\-]+|[\s,，.。、;；:：\-]+$/g, '');
    return { title: title || '纪念日', date: next, yearly: true, lunar: true, lm: month, ld: day };
  }

  const p = parseSchedule(s, new Date());
  if (!p) return null;
  let yearly = /每年|生日|纪念日|周年/.test(s);
  let title = p.title.replace(/每年/g, '').trim() || '纪念日';
  return { title, date: p.date, yearly, lunar: false };
}
