// The engine only reads ISO dates and the ones it prints itself. Plugins count on `new Date` for whatever a site
// writes, such as "May 6, 2024" or "2024-05-06 10:00", and lose the whole chapter list over one it can't read. This
// takes what browsers take.
const EngineDate = Date;

const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
const ZONE_HOURS = { z: 0, ut: 0, utc: 0, gmt: 0, est: -5, edt: -4, cst: -6, cdt: -5, mst: -7, mdt: -6, pst: -8, pdt: -7 };

const ISO = /^\d{4}(-\d{2}(-\d{2}(T.*)?)?)?$/;
const TIME = /(\d{1,2}):(\d{2})(?::(\d{2})(?:\.(\d{1,3})\d*)?)?(?:\s*([ap])\.?m\b\.?)?/;
const OFFSET = /(?:\b(?:utc|gmt)\s*)?([+-])(\d{1,2}):?(\d{2})?\s*$/;

const fullYear = year => (year < 50 ? 2000 + year : year < 100 ? 1900 + year : year);

const readDay = (numbers, namedMonth) => {
  const [first, second = 1, third = 1] = numbers;
  if (namedMonth !== -1 && numbers.length > 0) {
    return first > 31 ? [first, namedMonth, second] : [second, namedMonth, first];
  }
  if (numbers.length < 3) return null;
  return first > 31 ? [first, second - 1, third] : [third, first - 1, second];
};

const parseLoosely = text => {
  let rest = text.toLowerCase().replace(/\([^)]*\)/g, ' ');
  const time = TIME.exec(rest);
  let offsetMinutes = null;
  if (time) {
    let afterTime = rest.slice(time.index + time[0].length);
    const offset = OFFSET.exec(afterTime);
    if (offset) {
      offsetMinutes = (offset[1] === '-' ? -1 : 1) * (Number(offset[2]) * 60 + Number(offset[3] ?? 0));
      afterTime = afterTime.slice(0, offset.index);
    }
    rest = `${rest.slice(0, time.index)} ${afterTime}`;
  }

  const numbers = [];
  let month = -1;
  for (const token of rest.match(/\d+|[^\s\d,./:;-]+/g) ?? []) {
    if (/^\d/.test(token)) {
      numbers.push(Number(token));
      continue;
    }
    const namedMonth = MONTHS.indexOf(token.slice(0, 3));
    if (namedMonth !== -1) month = namedMonth;
    else if (numbers.length > 0 && token in ZONE_HOURS) offsetMinutes = ZONE_HOURS[token] * 60;
    // "2 days ago" is for the plugin to work out
    else if (numbers.length > 0 && !/^(t|(mon|tues?|wed(nes)?|thu(rs)?|fri|sat(ur)?|sun)(day)?)$/.test(token)) return NaN;
  }

  const date = readDay(numbers, month);
  if (!date || date[1] > 11 || date[1] < 0 || date[2] > 31 || date[2] < 1) return NaN;
  const [, hour = 0, minute = 0, second = 0, fraction = '0', half] = time ?? [];
  const hours = half ? (Number(hour) % 12) + (half === 'p' ? 12 : 0) : Number(hour);
  const parts = [
    fullYear(date[0]), date[1], date[2], hours, Number(minute), Number(second), Number(fraction.padEnd(3, '0')),
  ];
  return offsetMinutes === null
    ? new EngineDate(...parts).getTime()
    : EngineDate.UTC(...parts) - offsetMinutes * 60000;
};

const parseByEngine = EngineDate.parse;
const parse = value => {
  const text = String(value).trim();
  return ISO.test(text) ? parseByEngine(text) : parseLoosely(text);
};

globalThis.Date = new Proxy(EngineDate, {
  construct: (target, args, newTarget) =>
    Reflect.construct(target, args.length === 1 && typeof args[0] === 'string' ? [parse(args[0])] : args, newTarget),
});
EngineDate.parse = parse;
EngineDate.prototype.constructor = Date;

/** A plugin gives a chapter's date the way the site writes it, the app only reads ISO. */
export const toIsoDate = value => {
  const date = new Date(value ?? NaN);
  return Number.isNaN(date.getTime()) ? value : date.toISOString();
};
