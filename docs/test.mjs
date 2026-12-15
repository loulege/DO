import {
  parseSchedule, parseCountdown, toLunar, lunarToSolar, nextLunar, lunarText, cnNum, monthName, dayName
} from './core.js';

let pass = 0; const fails = [];
function check(name, ok) { if (ok) pass++; else fails.push(name); }
function eq(name, a, b) { check(name + '（期望 ' + b + '，实际 ' + a + '）', a === b); }

const TODAY = new Date(2026, 11, 13);
const NOW = new Date(2026, 11, 13, 10, 0);

// 中文数字
eq('七', cnNum('七'), 7);
eq('十二', cnNum('十二'), 12);
eq('二十三', cnNum('二十三'), 23);
eq('两', cnNum('两'), 2);

// 日程解析
const a = parseSchedule('明天下午三点开会', NOW, TODAY);
eq('标题', a.title, '开会');
eq('日期', a.date.getDate() + '/' + (a.date.getMonth() + 1), '14/12');
eq('开始', a.start, '15:00');
eq('结束', a.end, '16:00');

const b = parseSchedule('明天七点起床', NOW, TODAY);
eq('中文时间', b.start, '07:00');
eq('中文标题', b.title, '起床');

const c = parseSchedule('每周三晚上7点健身', NOW, TODAY);
check('每周重复', c.weekly === true);
eq('星期', c.weekdays[0], 3);
eq('每周时间', c.start, '19:00');

const d = parseSchedule('下午三点健身两个小时', NOW, TODAY);
eq('时长两小时', d.end, '17:00');

const e = parseSchedule('明天早自习', NOW, TODAY);
eq('模糊时间默认八点', e.start, '08:00');

// 农历换算
const l = toLunar(TODAY);
check('2026-12-13 是农历十一月初五', l && l[1] === 11 && l[2] === 5);
eq('农历文字', lunarText(TODAY), '农历冬月初五');
eq('月名', monthName(12), '腊月');
eq('日名', dayName(8), '初八');

const spring = toLunar(new Date(2026, 1, 17));
check('2026 春节是正月初一', spring && spring[1] === 1 && spring[2] === 1);
const leap = toLunar(new Date(2023, 2, 22));
check('2023-03-22 是闰二月初一', leap && leap[1] === 2 && leap[2] === 1 && leap[3] === 1);

const back = lunarToSolar(2026, 11, 5);
eq('农历转回公历', back.getFullYear() + '-' + (back.getMonth() + 1) + '-' + back.getDate(), '2026-12-13');

const nextMid = nextLunar(8, 15, TODAY);
eq('下一次中秋', nextMid.getFullYear() + '/' + (nextMid.getMonth() + 1) + '/' + nextMid.getDate(), '2027/9/15');

// 倒数日解析
const cd = parseCountdown('十月初四纪念日', TODAY);
check('裸写农历识别', cd && cd.lunar && cd.lm === 10 && cd.ld === 4);
eq('农历标题', cd.title, '纪念日');

const festival = parseCountdown('中秋节', TODAY);
check('中秋按农历八月十五', festival && festival.lunar && festival.lm === 8 && festival.ld === 15);
eq('节日标题', festival.title, '中秋');

const laba = parseCountdown('腊八节', TODAY);
check('腊八按农历腊月初八', laba && laba.lm === 12 && laba.ld === 8);

console.log('通过 ' + pass + ' 项，失败 ' + fails.length + ' 项');
fails.forEach(function (f) { console.log('  ✗ ' + f); });
if (fails.length) process.exit(1);
console.log('全部通过');
