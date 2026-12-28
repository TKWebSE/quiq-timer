// Workout log: squats (+50), dumbbell lifts (+5), walk and sleep (start / stop). The 送る button adds the new records as rows to the Supabase table events.
const M = Modifier, P = ColorProvider, { Normal, SemiBold, Bold } = FontWeight, middle = Alignment.CenterVertically, gap = Arrangement.spacedBy;
const K = { ground: P("#0E3B43", "#08252A"), ink: P("#FFFFFF", "#FFFFFF"), soft: P("#CFE7EA", "#C2D9DC"), line: P("#5E9EA6", "#4C7C83"), accent: P("#7CFFB2", "#6CF2A2"), onAccent: P("#0E3B43", "#08252A"), track: P("#2B6A73", "#1E4D55"), mate: P("#FFD23F", "#FFD23F"), onMate: P("#0E3B43", "#08252A") };
// A small mark before each name: flame (squats), dumbbell, walker, bed.
const GLYPHS = [
  "M10.4 2.6C11 6 15.6 8 15.6 12.2C15.6 15.2 13.1 17.4 10 17.4C6.9 17.4 4.4 15.2 4.4 12.2C4.4 10.2 5.4 8.6 6.6 7.4C6.9 8.6 7.5 9.3 8.3 9.6C8.1 6.8 8.9 4.4 10.4 2.6Z",
  "M4.6 5.6L7 5.6L7 14.4L4.6 14.4ZM13 5.6L15.4 5.6L15.4 14.4L13 14.4ZM7 10L13 10M2.4 8L2.4 12M17.6 8L17.6 12",
  "M12.4 3.6A1.2 1.2 0 1 1 10 3.6A1.2 1.2 0 1 1 12.4 3.6ZM5.6 10.4L7 7.6L10.2 6.8L12.2 9.6L14.6 10.4M10.2 6.8L9 11.4L11.8 13.6L12.4 17.4M9 11.4L8.2 14.4L6 17.2",
  "M2.8 4.4L2.8 16M2.8 13.4L17.2 13.4M17.2 16L17.2 10C17.2 8.6 16.2 7.6 14.8 7.6L9.2 7.6L9.2 13.4M7.4 9.6A1.4 1.4 0 1 1 4.6 9.6A1.4 1.4 0 1 1 7.4 9.6Z"];
const mark = (i, s = 20) => Canvas(M.size(s), { viewport: [20, 20] }, d => d.drawPath({ path: Path(GLYPHS[i]), color: K.accent, style: Stroke({ width: s / 11, cap: StrokeCap.Round }) }));
const PROJECT = "ssfshwbaorixrazrpzkw";
const DAY = 86400000, NAMES = ["スクワット", "ダンベル", "散歩", "睡眠"], UNITS = ["回", "回", "分", "分"], STEP = [50, 5], TIMER = ["walkStart", "sleepStart"];
const keyOf = (ms, tz) => new Intl.DateTimeFormat("en-CA", { timeZone: tz, year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date(ms));
const dayOfKey = k => Date.UTC(+k.slice(0, 4), +k.slice(5, 7) - 1, +k.slice(8, 10)) / DAY;
const keyOfDay = d => new Date(d * DAY).toISOString().slice(0, 10);
const fmt = (i, v) => i < 2 ? v.toLocaleString("ja-JP") + "回" : Math.abs(v) < 60 ? v + "分" : Math.round(v / 6) / 10 + "時間";
const midnights = (now, n = 3) => Array.from({ length: n }, (_, i) => { const d = new Date(now); return { at: new Date(d.getFullYear(), d.getMonth(), d.getDate() + i + 1).getTime() + 1000, state: {} }; });
const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...more });
const fit = (lo, hi) => ({ autoSize: TextAutoSize.StepBased({ minFontSize: lo, maxFontSize: hi }) });
const log = (s, k) => { const r = s.hist[k] ?? []; return [0, 1, 2, 3].map(i => r[i] ?? 0); };
const put = (s, k, i, dv) => { const row = log(s, k); row[i] = Math.max(0, row[i] + dv); s.hist = Object.fromEntries([...Object.entries(s.hist).filter(([d]) => d !== k).slice(-69), [k, row]]); };
const queue = (ctx, i, v, note) => { const s = ctx.state; s.pending = [...s.pending.slice(-199), { at: ctx.now, i, v, note }]; };
const record = (ctx, i, v, note = "") => { const s = ctx.state, k = keyOf(ctx.now, ctx.timeZone); put(s, k, i, v); s.undo = [...s.undo.slice(-19), { k, i, v }]; queue(ctx, i, v, note); };
const q = t => "'" + String(t).replace(/'/g, "''") + "'";
// Sends the records not sent yet as rows of events. The same rows again within 20 s go through when the app asks for a second tap.
const flush = async ctx => {
  const s = ctx.state, rows = s.pending.slice(0, 60);
  if (!rows.length) return;
  const sql = "insert into public.events (at, kind, value, unit, source, note) values " + rows.map(r => "(" + [q(new Date(r.at).toISOString()), q(NAMES[r.i]), Number(r.v), q(UNITS[r.i]), q("ウィジェット"), q(r.note)].join(", ") + ")").join(", ") + ";";
  try {
    await connector.call("execute_sql", { project_id: PROJECT, query: sql });
    s.pending = s.pending.slice(rows.length); s.armed = null;
  } catch (e) {
    if (e.confirm) { s.armed = { until: ctx.now + 20000 }; return; }
    s.armed = null;
    if (e.declined) return;
    throw e;
  }
};

widget = {
  initialState: { hist: {}, undo: [], walkStart: null, sleepStart: null, view: "week", pending: [], armed: null }, refreshMinutes: 720,
  timeline(ctx) { const a = ctx.state.armed; return [...(a ? [{ at: a.until, state: { armed: null } }] : []), ...midnights(ctx.now)]; },
  leftOut: { small: ["undo", "view", "walk", "sleep", "send"], wide: ["view"], tall: ["view"] },
  actions: {
    add(ctx, a) { const i = a?.i === 1 ? 1 : 0; record(ctx, i, STEP[i]); },
    walk(ctx) { timer(ctx, 2); },
    sleep(ctx) { timer(ctx, 3); },
    undo(ctx) { const s = ctx.state, u = s.undo[s.undo.length - 1]; if (!u) return; s.undo = s.undo.slice(0, -1); put(s, u.k, u.i, -u.v); queue(ctx, u.i, -u.v, "取り消し"); },
    async send(ctx) { await flush(ctx); },
    view(ctx, a) { ctx.state.view = a?.v === "month" ? "month" : "week"; },
  },
  render(ctx) {
    const s = ctx.state, W = ctx.width, H = ctx.height, f = ctx.size, E = edge(ctx), inner = W - 2 * E, on = i => s[TIMER[i - 2]] != null;
    const tk = keyOf(ctx.now, ctx.timeZone), td = dayOfKey(tk), vals = log(s, tk), month = s.view === "month", armed = s.armed && s.armed.until > ctx.now, waiting = s.pending.length;
    const value = (i, size) => i >= 2 && on(i) ? Chronometer(M, { base: s[TIMER[i - 2]], fontSize: size, fontWeight: Bold, color: K.mate })
      : say(fmt(i, vals[i]), size, Bold, vals[i] > 0 ? K.accent : K.ink, M, { fontFeatureSettings: "tnum", ...fit(15, size) });
    const name = (i, size, lo = size) => say(i >= 2 && on(i) ? NAMES[i] + "中" : NAMES[i], size, SemiBold, K.ink, M, lo < size ? fit(lo, size) : {});
    const marked = (i, size) => Box(M.fillMaxWidth().height(Math.ceil(size * 1.25)), { contentAlignment: Alignment.CenterStart }, value(i, size));
    const named = (i, size, lo = size, marks = true) => Row(M.fillMaxWidth().height(size + 4), { verticalAlignment: middle, horizontalArrangement: gap(4) }, marks ? mark(i, 20) : null, Box(M.weight(1), name(i, size, lo)));
    const tap = i => i < 2 ? action("add", { i }) : action(i === 2 ? "walk" : "sleep");
    const word = i => i < 2 ? "+" + STEP[i] : i === 2 ? (on(2) ? "終了" : "開始") : (on(3) ? "起きた" : "寝る");
    const lit = i => i >= 2 && on(i);
    const button = (i, h, m = M) => Button(m.height(h), { onClick: tap(i), shape: CircleShape, colors: ButtonDefaults.buttonColors({ containerColor: lit(i) ? K.mate : K.accent, contentColor: K.onAccent }), contentPadding: PaddingValues({ horizontal: 6 }) }, say(word(i), 17, Bold));
    const iconButton = (i, d) => FilledIconButton(M.size(d), { onClick: tap(i), colors: IconButtonDefaults.filledIconButtonColors({ containerColor: lit(i) ? K.mate : K.accent, contentColor: K.onAccent }) },
      Icon(i < 2 ? "add" : lit(i) ? "stopFilled" : i === 2 ? "playFilled" : "moon", M.size(20), { bold: true, contentDescription: NAMES[i] + " " + word(i) }));
    const undo = (h = 40) => OutlinedButton(M.size(h), { onClick: action("undo"), enabled: s.undo.length > 0, shape: CircleShape, border: BorderStroke(1, K.line), colors: ButtonDefaults.outlinedButtonColors({ contentColor: K.ink }), contentPadding: PaddingValues(0) }, Icon("arrowBendUpLeft", M.size(20), { bold: true, contentDescription: "取り消す" }));
    // Records not yet in Supabase: a button that sends them, in a slot that stays when there are none.
    const send = (h = 40) => Button(M.height(h).width(inner < 130 ? 52 : 92).alpha(waiting ? 1 : 0), { onClick: action("send"), enabled: waiting > 0, shape: CircleShape, colors: ButtonDefaults.buttonColors({ containerColor: K.mate, contentColor: K.onMate }), contentPadding: PaddingValues({ horizontal: 4 }) }, say(inner < 130 ? (armed ? "再送" : "送る") : armed ? "もう一度" : "送る " + Math.min(waiting, 99), 15, Bold, K.onMate, M, fit(13, 15)));
    const root = c => Surface({ color: K.ground, contentColor: K.ink }, c);
    // The head: what is unsent (or the day) and the send and undo buttons.
    const status = waiting ? "未送信 " + waiting + "件" : "今日の記録";
    const head = (h, text) => Row(M.fillMaxWidth().height(h), { verticalAlignment: middle, horizontalArrangement: gap(8) }, text ? say(text, 17, SemiBold, K.ink, M.weight(1), fit(13, 17)) : Spacer(M.weight(1)), send(h), undo(h));
    const todayRow = (i, narrow, small = false) => small
      ? Row(M.fillMaxWidth().heightIn({ min: 36 }), { verticalAlignment: middle, horizontalArrangement: gap(4) }, Column(M.weight(1), named(i, 13, 11, false), marked(i, 20)), iconButton(i, 32))
      : narrow
      ? Column(M.fillMaxWidth(), named(i, 15, 13), Row(M.fillMaxWidth(), { verticalAlignment: middle, horizontalArrangement: gap(4) }, Box(M.weight(1), marked(i, 28)), iconButton(i, 40)))
      : Row(M.fillMaxWidth().heightIn({ min: 48 }), { verticalAlignment: middle, horizontalArrangement: gap(8) }, Column(M.weight(1), named(i, 15), marked(i, 28)), button(i, 48, M.width(76)));
    const grid = (narrow, m = M, small = false) => Column(m.fillMaxWidth(), { verticalArrangement: Arrangement.SpaceEvenly }, [[0, 2], [1, 3]].map(p => Row(M.fillMaxWidth(), { horizontalArrangement: gap(12) }, p.map(i => Box(M.weight(1), todayRow(i, narrow, small))))));
    // The look back: the last 7 days, or this month in 7-day blocks.
    const week = Array.from({ length: 7 }, (_, j) => td - 6 + j), first = td - (+tk.slice(8, 10)) + 1, mdays = new Date(Date.UTC(+tk.slice(0, 4), +tk.slice(5, 7), 0)).getUTCDate();
    const mlist = Array.from({ length: mdays }, (_, j) => first + j);
    const series = (i, list) => list.map(d => d > td ? 0 : log(s, keyOfDay(d))[i]);
    const add = v => v.reduce((x, y) => x + y, 0);
    const values = i => month ? Array.from({ length: Math.ceil(mdays / 7) }, (_, j) => add(series(i, mlist.slice(j * 7, j * 7 + 7)))) : series(i, week);
    const now = month ? Math.floor((td - first) / 7) : 6;
    const sum = i => fmt(i, add(month ? series(i, mlist) : series(i, week)));
    const bars = (i, w, h) => { const v = values(i), n = v.length, top = Math.max([100, 10, 30, 480][i] * (month ? 3 : 1), ...v);
      return Canvas(M.size(w, h).semantics({ contentDescription: NAMES[i] + (month ? " 今月 " : " 直近7日 ") + sum(i) + ", " + v.map(x => fmt(i, x)).join(", ") }), d => { const g = 4, bw = (w - (n - 1) * g) / n, stub = Math.min(8, h);
        v.forEach((x, j) => { const bh = x > 0 ? Math.max(stub + 4, h * x / top) : stub; d.drawRoundRect({ color: x > 0 || j === now ? K.accent : K.track, topLeft: Offset(j * (bw + g), h - bh), size: Size(bw, bh), cornerRadius: CornerRadius(Math.min(4, bw / 2)) }); }); }); };
    // The name and the total take less room in a narrow cell, so the bars keep theirs.
    const lookRow = (i, w, h) => { const nw = w < 300 ? 76 : 104, tw = w < 300 ? 64 : 84;
      return Row(M.fillMaxWidth(), { verticalAlignment: Alignment.Bottom, horizontalArrangement: gap(8) }, say(NAMES[i], w < 300 ? 13 : 15, SemiBold, K.ink, M.width(nw)), bars(i, w - nw - tw - 16, h), say(sum(i), w < 300 ? 13 : 15, Bold, K.ink, M.width(tw), { textAlign: TextAlign.End, ...fit(11, w < 300 ? 13 : 15) })); };
    const seg = (text, v) => { const sel = (v === "month") === month;
      return Box(M.size(52, 40).clip(CircleShape).background(sel ? K.accent : Color.Transparent).border(1, K.line, CircleShape).selectable(sel, action("view", { v })), { contentAlignment: Alignment.Center }, say(text, 15, sel ? Bold : Normal, sel ? K.onAccent : K.ink)); };

    if (f === "small") return root(Column(M.fillMaxSize().padding({ horizontal: E, vertical: 16 }), { verticalArrangement: Arrangement.SpaceEvenly }, todayRow(0, true), todayRow(1, true)));
    const colNarrow = (inner - 12) / 2 < 170;
    if (f === "wide" && H < 160) return root(Box(M.fillMaxSize().padding({ horizontal: 16, vertical: 8 }), { contentAlignment: Alignment.Center }, grid(true, M, true)));
    if (f === "wide") return root(Column(M.fillMaxSize().padding({ start: W < 320 ? 16 : E, end: 16, top: 12, bottom: 12 }), { verticalArrangement: gap(6) }, head(32, W >= 320 ? status : null), grid(colNarrow, M.weight(1), H < 190)));
    if (f === "tall") return root(Column(M.fillMaxSize().padding({ horizontal: E, top: E, bottom: 16 }), { verticalArrangement: gap(H < 340 ? 4 : 8) }, head(H < 380 ? 32 : 40, null),
      Column(M.weight(1), { verticalArrangement: Arrangement.SpaceEvenly }, [0, 1, 2, 3].map(i => todayRow(i, inner < 160, H < 380)))));
    const stacked = inner < 300, headH = H < 340 ? 32 : 40, topH = stacked ? 92 : 128, room = H - 32 - headH - 8 - topH - 8 - 48, showLook = room >= 72;
    return root(Column(M.fillMaxSize().padding({ horizontal: E, top: 16, bottom: 16 }), { verticalArrangement: gap(8) }, head(headH, stacked ? null : status),
      stacked ? grid(true, M, true) : Row(M.fillMaxWidth(), { horizontalArrangement: gap(12), verticalAlignment: Alignment.Bottom }, [0, 1, 2, 3].map(i => Column(M.weight(1), { verticalArrangement: gap(2) }, mark(i, 20), name(i, inner < 340 ? 13 : 15), marked(i, 28), Spacer(M.height(4)), button(i, 44, M.fillMaxWidth())))),
      showLook ? [Spacer(M.weight(1)), Row(M.fillMaxWidth().height(40), { verticalAlignment: middle, horizontalArrangement: gap(6) }, say(month ? (+tk.slice(5, 7)) + "月の記録" : "直近7日", 17, SemiBold, K.ink, M.weight(1)), seg("週", "week"), seg("月", "month")),
        Column(M, { verticalArrangement: gap(8) }, [0, 1, 2, 3].map(i => lookRow(i, inner, Math.min(64, Math.max(14, Math.floor((room - 24) / 4))))))] : null));
  },
};
// A timer of walk (i = 2) or sleep (i = 3): the first tap starts it, the second ends it and records the minutes (5 hours of walk, 16 of sleep at most).
function timer(ctx, i) {
  const s = ctx.state, key = TIMER[i - 2];
  if (s[key] == null) { s[key] = ctx.now; return; }
  const m = Math.min(i === 2 ? 300 : 960, Math.round((ctx.now - s[key]) / 60000)), started = s[key];
  s[key] = null;
  if (m > 0) record(ctx, i, m, "開始 " + new Date(started).toISOString());
}
