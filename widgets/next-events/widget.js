const M = Modifier, { Normal, Medium, SemiBold, Bold } = FontWeight, middle = Alignment.CenterVertically;
const K = { ground: ColorProvider("#FEC4BE", "#431614"), ink: ColorProvider("#371210", "#FFEDEB"), soft: ColorProvider("#693835", "#D0B4B2"), muted: ColorProvider("#6F3D39", "#BFA09E"), box: ColorProvider("#FFABA3", "#572220"), line: ColorProvider("#A87773", "#8A6866"), accent: ColorProvider("#8A0314", "#FFB0A9"), onAccent: ColorProvider("#FFFFFF", "#431614"), track: ColorProvider("#D49F99", "#6E4745") };

// SYSTEM
const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...(more?.maxLines > 1 && size < 20 ? { lineHeight: size * 1.3 } : {}), ...more });
const well = (K, m, ...kids) => Column(m.background(K.box, RoundedCornerShape(16)).padding({ horizontal: 14, vertical: 12 }), ...kids);
const tag = (K, text, width, lit = true, size = 15) => Box(M.width(width).heightIn({ min: size > 13 ? 36 : 30 }).background(lit ? K.accent : K.box, RoundedCornerShape(10)), { contentAlignment: Alignment.Center }, say(text, size, FontWeight.Bold, lit ? K.onAccent : K.ink, M, { fontFeatureSettings: "tnum" }));
const fits = (room, pitch, ctx) => Math.max(1, Math.floor(room / (pitch * Math.min(ctx.fontScale, 1.2)) + (ctx.fontScale > 1 ? 0.15 : 0)));
const str = v => (typeof v === "string" ? v : "");

// DATES
const DAY = 86400000;
const dayAt = (year, month, day) => Date.UTC(year, month - 1, day) / DAY;
const FORMATS = new Map(), formatOf = (locale, options) => { const key = locale + JSON.stringify(options); if (!FORMATS.has(key)) FORMATS.set(key, new Intl.DateTimeFormat(locale, options)); return FORMATS.get(key); };
const dayOf = (when, zone) => {
  if (typeof when === "string" && /^\d{4}-\d{2}-\d{2}([T ][\d:.]+)?$/.test(when)) return dayAt(+when.slice(0, 4), +when.slice(5, 7), +when.slice(8, 10));
  if (typeof when === "number" && Math.abs(when) < 1e7) return when;
  const date = new Date(typeof when === "number" && when >= 1e9 && when < 4e9 ? when * 1000 : when ?? NaN), p = {};
  if (isNaN(date)) return NaN;
  for (const { type, value } of formatOf("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric" }).formatToParts(date)) p[type] = +value;
  return dayAt(p.year, p.month, p.day);
};
const sayDay = (day, locale, options = { weekday: "short", month: "short", day: "numeric" }) => formatOf(locale, { ...options, timeZone: "UTC" }).format(new Date(day * DAY));
const daysFrom = (first, n) => Array.from({ length: n }, (_, i) => first + i);
const midnights = (now, n = 3) => Array.from({ length: n }, (_, i) => { const d = new Date(now); return { at: new Date(d.getFullYear(), d.getMonth(), d.getDate() + i + 1).getTime() + 1000, state: {} }; });

// the time as the API wants it: local, with no offset
const local = (ms, zone) => formatOf("sv-SE", { timeZone: zone, year: "numeric", month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23" }).format(new Date(ms)).replace(" ", "T");
const seen = r => { if (!r.text) return r.data; try { return JSON.parse(r.text); } catch { return JSON.parse("[" + r.text.replace(/}\n{/g, "},{") + "]"); } };
// Read the events with care: another shape throws, so that the failure shows; Google leaves an empty list out
const rowsOf = r => {
  const d = seen(r); if (!d || typeof d !== "object") throw new Error("list_events gave another shape");
  const list = Array.isArray(d.events) ? d.events : d.timeZone && !d.nextPageToken && !("events" in d) ? [] : null;
  if (!list) throw new Error("list_events gave another shape");
  return list.filter(e => e && e.id && e.status !== "cancelled" && e.eventType !== "WORKING_LOCATION" && !(Array.isArray(e.attendees) && e.attendees.some(a => a && a.self && a.responseStatus === "declined")))
    .map(e => { const url = str(e.htmlLink).startsWith("https://www.google.com/") ? e.htmlLink : null;
      return e.start?.date ? { id: String(e.id), t: str(e.summary).slice(0, 120) || "(タイトルなし)", d: str(e.start.date), de: str(e.end?.date) || str(e.start.date), url }
        : { id: String(e.id), t: str(e.summary).slice(0, 120) || "(タイトルなし)", s: Date.parse(e.start?.dateTime), e: Date.parse(e.end?.dateTime ?? e.start?.dateTime), url }; })
    .filter(e => e.d || !isNaN(e.s)).slice(0, 40);
};
const EVERY = 30, LATE = (EVERY * 2) * 60000;

widget = {
  initialState: { ev: [], at: 0 }, refreshMinutes: EVERY,
  leftOut: { small: ["refresh"] },
  async load(ctx) {
    const from = Math.floor(ctx.now / 3600000) * 3600000;
    ctx.state.ev = rowsOf(await connector.call("list_events", { startTime: local(from, ctx.timeZone), endTime: local(from + 7 * DAY, ctx.timeZone), orderBy: "startTime", pageSize: 40 }));
    ctx.state.at = ctx.now;
  },
  // a past event drops out at its end, and the day words turn at midnight
  timeline(ctx) {
    const ends = (ctx.state.ev ?? []).filter(e => e.e > ctx.now && e.e < ctx.now + DAY).map(e => ({ at: e.e + 1000, state: {} }));
    return [...ends, ...midnights(ctx.now, 2)].sort((a, b) => a.at - b.at).slice(0, 24);
  },
  actions: { async refresh(ctx) { await widget.load(ctx); } },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, E = edge(ctx), zone = ctx.timeZone, s = ctx.state, today = dayOf(ctx.now, zone);
    const dayOfE = e => (e.d ? dayOf(e.d) : dayOf(e.s, zone));
    const live = (s.ev ?? []).filter(e => (e.d ? dayOf(e.de) > today : e.e > ctx.now)).sort((a, b) => (dayOfE(a) - dayOfE(b)) || ((a.d ? 0 : a.s) - (b.d ? 0 : b.s)));
    const hm = ms => formatOf("ja-JP", { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: zone }).format(new Date(ms));
    const dayWord = day => (day === today ? "今日" : day === today + 1 ? "明日" : day === today + 2 ? "明後日" : sayDay(day, "ja-JP", { month: "numeric", day: "numeric", weekday: "short" }));
    const timeOf = e => (e.d ? "終日" : hm(e.s));
    const failed = !!ctx.loadError && ctx.now - s.at > LATE;
    const next = live[0], rest = live.slice(1);
    // the head: a quiet label, the next event as the hero, its day and time under it
    const refresh = f === "small" ? null : IconButton(M.size(40), { onClick: action("refresh") }, Icon("arrowClockwise", M.size(20), { bold: true, tint: K.ink, contentDescription: "更新" }));
    const label = Row(M.fillMaxWidth().heightIn({ min: 32 }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(6) }, W < 160 ? null : Icon("calendar", M.size(20), { tint: K.ink }), say(W < 160 ? "予定" : "次の予定", 15, Normal, K.soft, M.weight(1)), refresh);
    const now = next && !next.d && next.s <= ctx.now;
    const when = next ? (now ? "進行中 〜" + hm(next.e) : dayWord(dayOfE(next)) + (ctx.size === "large" ? "" : " " + timeOf(next))) : failed ? "あとで更新" : s.at ? "この先7日" : "Googleカレンダー";
    const big = next ? next.t : failed ? "表示できません" : s.at ? "予定なし" : "読み込み中";
    const heroSize = W < 250 ? 20 : 28;
    const head = Column(M.fillMaxWidth().heightIn({ min: 48 }).clickable(openUrl(next?.url ?? null)), { verticalArrangement: Arrangement.spacedBy(6) },
      say(big, heroSize, Bold, K.ink, M, { maxLines: 2 }), Row({ verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) }, next && f === "large" ? tag(K, now ? "今" : timeOf(next), 56 * ctx.fontScale, true, 13) : null, say(when, 15, SemiBold, now ? K.accent : K.soft, M, { maxLines: 2 })));
    // the rows: in room, a tag with the time before each, today's lit; where narrow, the time under the title
    const tags = f === "large" && W >= 300;
    const short = day => (day - today <= 2 ? dayWord(day) : sayDay(day, "ja-JP", { month: "numeric", day: "numeric" }));
    const headH = f === "small" ? 0 : f === "wide" ? 0 : 2 * heroSize * 1.3 + 6 + (W >= 250 ? 36 : 20) + 10;
    const room = H - 2 * E + 6 - 42 - headH - (f === "large" && H >= 480 ? 90 : 0) - (f === "wide" ? 12 : 0);
    const k = fits(Math.max(44, room), 50, ctx);
    // wide: 1 line a row, the title and its day and time side by side
    const flatRows = false;
    const rowOf = (e, lit, n) => { const at = (tags ? dayWord(dayOfE(e)) : short(dayOfE(e)) + " " + timeOf(e)), meta = say(at, 13, lit ? SemiBold : Normal, lit ? K.accent : K.soft, M, { fontFeatureSettings: "tnum" });
      const words = flatRows ? null : Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(4) }, say(e.t, 13, SemiBold, K.ink), meta);
      return Row(M.fillMaxWidth().fillParentMaxHeight(1 / n).clickable(openUrl(e.url)), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(10) },
        tags ? tag(K, timeOf(e), 52 * ctx.fontScale, dayOfE(e) === today, 13) : null, words, flatRows ? say(e.t, 15, SemiBold, K.ink, M.weight(1)) : null, flatRows ? meta : null); };
    const listOf = (items, firstLit) => { const n = Math.max(1, Math.min(flatRows ? fits(Math.max(40, room), 40, ctx) : k, items.length));
      return items.length ? LazyColumn(M.fillMaxWidth().weight(1), itemsIndexed(items, { key: (i, e) => e.id }, (i, e) => rowOf(e, firstLit && i === 0, n))) : null; };
    const none = (m) => Box(m, { contentAlignment: Alignment.CenterStart }, say(next ? "このあとの予定はなし" : when, 13, Normal, K.soft, M, { maxLines: 2 }));
    const listOr = (items, firstLit) => listOf(items, firstLit) ?? none(M.fillMaxWidth().weight(1));
    // large, from 480 high: the week (made before the rows count their room), 7 days with the number of events
    const week = f === "large" && H >= 480 ? well(K, M.fillMaxWidth(), Row(M.fillMaxWidth(), { horizontalArrangement: Arrangement.SpaceBetween },
      daysFrom(today, 7).map(day => { const n = live.filter(e => dayOfE(e) === day).length;
        return Column(M.semantics({ contentDescription: dayWord(day) + " " + n + "件" }), { horizontalAlignment: Alignment.CenterHorizontally, verticalArrangement: Arrangement.spacedBy(4) },
          say(sayDay(day, "ja-JP", { weekday: "short" }), 13, day === today ? SemiBold : Normal, day === today ? K.accent : K.soft), say(n ? n + "件" : "–", 15, SemiBold, n ? K.ink : K.muted, M, { fontFeatureSettings: "tnum" })); }))) : null;
    if (f === "wide" && H < 130) return Surface({ color: K.ground, contentColor: K.ink }, Row(M.fillMaxSize().padding({ start: E, end: 8, vertical: 12 }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) },
      Column(M.weight(1).clickable(openUrl(next?.url ?? null)), { verticalArrangement: Arrangement.spacedBy(4) }, say(big, 17, Bold, K.ink), say(when, 15, SemiBold, now ? K.accent : K.soft)), refresh));
    const frame = (...kids) => Surface({ color: K.ground, contentColor: K.ink }, Column(M.fillMaxSize().padding({ start: E, end: f === "small" ? E : 8, top: E - 6, bottom: E }), { verticalArrangement: Arrangement.spacedBy(10) }, label, kids));
    const inset = (m, ...kids) => Column(m.padding({ end: f === "small" ? 0 : 12 }), { verticalArrangement: Arrangement.spacedBy(10) }, kids);
    // small: all events as 1 list, the next one first and lit
    if (f === "small") return frame(live.length ? listOf(live, true) : inset(M.weight(1), head));
    // wide: the next event at the start, the rows that follow beside it
    if (f === "wide") return frame(Row(M.fillMaxWidth().weight(1).padding({ end: 12 }), { horizontalArrangement: Arrangement.spacedBy(16) },
      Column(M.weight(0.45).clickable(openUrl(next?.url ?? null)), { verticalArrangement: Arrangement.spacedBy(6) }, say(big, 17, Bold, K.ink, M, { maxLines: 3 }), say(when, 13, SemiBold, now ? K.accent : K.soft, M, { maxLines: 2 })),
      Column(M.weight(0.55).fillMaxHeight(), listOr(rest, false))));
    return frame(inset(M, head), week ? inset(M, week) : null, inset(M.weight(1), listOr(rest, false)));
  },
};
