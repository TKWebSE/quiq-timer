const M = Modifier, { Normal, SemiBold, Bold, ExtraBold } = FontWeight, middle = Alignment.CenterVertically;
// neon on black, the same set as the USD/JPY widget
const K = { ink: "#F2FBFF", soft: "#9AA6BF", box: "#121624", cyan: "#2EF2FF", pink: "#FF6EDB", sun: "#FFD23F", track: "#1E2436" };
// half see-through black: the wallpaper shows through, the neon still reads
const GROUND = Brush.verticalGradient([Color(0xD90E1120), Color(0xE605060A)]);
const PLACE = { name: "東京", lat: 35.68, lon: 139.69 };

const fade = (color, alpha) => (typeof color === "string" ? Color(color) : color).copy({ alpha });
const line = (width = 2, dash, cap = StrokeCap.Round) => ({ style: Stroke({ width, cap, ...(dash ? { pathEffect: PathEffect.dashPathEffect(dash) } : {}) }) });
const draw = (steps, w, h, color, more) => d => d.drawPath({ path: Path(steps.map(([k, ...v]) => k + v.map((n, i) => Math.round(n * (i % 2 ? h : w) * 100) / 100).join(" ")).join("")), color, ...more });
const scanlines = (w, h, gap = 4, color = Color(0x0FFFFFFF)) => { const p = Math.max(gap, 2, h / 98), d = []; for (let y = p / 2; y < h; y += p) d.push(["M", 0, y / h], ["L", 1, y / h]); return draw(d, w, h, color, line(p / 2, null, StrokeCap.Butt)); };
const paint = (d, parts) => parts.flat(20).forEach(part => part && part(d));

const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...(more?.maxLines > 1 && size < 20 ? { lineHeight: size * 1.3 } : {}), ...more });
const heroSize = (value, room, most = 56) => [56, 48, 40, 34, 28].find(s => s <= most && [...String(value)].reduce((w, c) => w + (/[0-9]/.test(c) ? 0.55 : c === "°" ? 0.35 : c > '\u2E7F' ? 1 : 0.62), 0) * s <= room * 0.92) ?? 22;
const hero = (value, room, m = M, most = 56) => say(value, heroSize(value, room, most), ExtraBold, K.cyan, m, { fontFamily: FontFamily.Condensed });
const well = (m, ...kids) => Column(m.background(K.box, RoundedCornerShape(16)).border(1, fade(K.cyan, 0.35), RoundedCornerShape(16)).padding({ horizontal: 14, vertical: 12 }), ...kids);
const fits = (room, pitch, ctx) => Math.max(1, Math.floor(room / (pitch * Math.min(ctx.fontScale, 1.2)) + (ctx.fontScale > 1 ? 0.15 : 0)));

// the sky as a neon sign: tubes along the shapes, in a 20 x 20 frame
const SKY = { low: "M5 17.4C3.3 17.4 2 16.1 2 14.4C2 12.9 3.1 11.6 4.6 11.4C5.3 9.6 7 8.4 9 8.4C11.4 8.4 13.3 10.1 13.7 12.4C14.9 12.7 15.8 13.7 15.8 14.9C15.8 16.3 14.7 17.4 13.3 17.4Z", mid: "M5.6 15.6C3.7 15.6 2.2 14.1 2.2 12.2C2.2 10.5 3.5 9 5.2 8.8C6 6.4 7.9 4.6 10.2 4.6C12.9 4.6 15.1 6.8 15.5 9.6C16.9 9.9 17.8 11.2 17.8 12.6C17.8 14.3 16.6 15.6 15 15.6Z", high: "M5.6 12.4C3.7 12.4 2.2 10.9 2.2 9C2.2 7.3 3.5 5.8 5.2 5.6C6 3.6 7.9 2.2 10.2 2.2C12.9 2.2 15.1 4.2 15.5 6.8C16.9 7.1 17.8 8.2 17.8 9.6C17.8 11.2 16.6 12.4 15 12.4Z",
  sunBig: "M10 5.5C12.5 5.5 14.5 7.5 14.5 10C14.5 12.5 12.5 14.5 10 14.5C7.5 14.5 5.5 12.5 5.5 10C5.5 7.5 7.5 5.5 10 5.5Z", raysBig: "M10 1.5L10 3M10 17L10 18.5M1.5 10L3 10M17 10L18.5 10M4 4L5 5M15 15L16 16M16 4L15 5M4 16L5 15",
  moonBig: "M12.5 3.2C9 3.8 6.4 6.8 6.4 10.4C6.4 14.4 9.6 17.6 13.6 17.6C14.6 17.6 15.6 17.4 16.4 17C15.2 17.9 13.7 18.4 12 18.4C7.6 18.4 4 14.8 4 10.4C4 6.4 7.2 3.2 11.2 3C11.7 3 12.1 3.1 12.5 3.2Z",
  sun: "M13 4.2C15.1 4.2 16.8 5.9 16.8 8C16.8 9.1 16.3 10.1 15.6 10.8M9.4 6.8C9.9 5.2 11.4 4.2 13 4.2", rays: "M13 1L13 2.2M17.9 3.1L17.1 3.9M20 8L18.8 8M8.1 3.1L8.9 3.9", moon: "M10.4 6.9C10.5 4.6 11.9 2.7 13.9 2C13.5 4.9 15.6 7.6 18.6 7.7C18.1 9.3 16.9 10.5 15.4 11",
  rain: "M6.4 14.6L5.4 17.8M10.4 14.6L9.4 17.8M14.4 14.6L13.4 17.8", drizzle: "M6 14.8L5.7 15.8M10 16.6L9.7 17.6M14 14.8L13.7 15.8", snow: "M6 15.2L6 15.3M10 15.2L10 15.3M14 15.2L14 15.3M8 17.8L8 17.9M12 17.8L12 17.9", fog: "M4 14.9L14 14.9M6 17.6L16 17.6", storm: "M10.8 13.2L7.6 16.6L9.8 16.6L9 19.4L12.6 15.6L10.2 15.6Z" };
const white = c => (c >= 71 && c <= 77) || c === 85 || c === 86;
const word = c => (c === 0 ? "快晴" : c === 1 ? "晴れ" : c === 2 ? "晴れ時々曇り" : c === 3 ? "曇り" : c <= 48 ? "霧" : c <= 57 ? "霧雨" : c <= 67 ? "雨" : c <= 77 ? "雪" : c <= 82 ? "にわか雨" : c <= 86 ? "にわか雪" : "雷雨");
const kindOf = c => (c <= 1 ? "clear" : c === 2 ? "partly" : c === 3 ? "cloud" : c <= 48 ? "fog" : c <= 57 ? "drizzle" : white(c) ? "snow" : c >= 95 ? "storm" : "rain");
// the sky as icons and plain boxes (no drawing), so the phone always shows it
const neon = (code, s, night, lit = true) => {
  const kind = kindOf(code), star = night ? K.pink : K.sun, cloud = lit ? K.cyan : K.soft, wet = lit ? K.pink : K.soft, box = M.size(s).semantics({ contentDescription: word(code) });
  const body = (k, m, tint) => Icon(k, m, { tint, bold: true });
  if (kind === "clear") return Box(box, { contentAlignment: Alignment.Center }, body(night ? "moonFilled" : "sunFilled", M.size(s), star));
  if (kind === "cloud") return Box(box, { contentAlignment: Alignment.Center }, body("cloud", M.size(s), cloud));
  if (kind === "partly") return Row(M.size(s * 1.35, s).semantics({ contentDescription: word(code) }), body(night ? "moonFilled" : "sunFilled", M.size(s * 0.6).align(Alignment.Top), star), body("cloud", M.size(s * 0.75).align(Alignment.Bottom), cloud));
  const w = Math.max(2, s * 0.08), marks = kind === "storm" ? body("lightning", M.size(s * 0.45), K.sun)
    : kind === "fog" ? Column({ verticalArrangement: Arrangement.spacedBy(w) }, [0, 1].map(() => Box(M.width(s * 0.6).height(w).background(cloud, CircleShape))))
    : Row({ horizontalArrangement: Arrangement.spacedBy(s * 0.12) }, [0, 1, 2].map(() => kind === "snow" ? Box(M.size(w * 1.4).background(cloud, CircleShape)) : Box(M.width(w).height(s * (kind === "drizzle" ? 0.16 : 0.28)).background(wet, CircleShape))));
  return Box(box, body("cloud", M.size(s * 0.78).align(Alignment.TopCenter), cloud), Box(M.align(Alignment.BottomCenter), marks));
};
const isF = ctx => (ctx.state.unit ?? ctx.units.temperature) === "fahrenheit";

widget = {
  initialState: { w: null, unit: null },
  refreshMinutes: 30,
  actions: { async refresh(ctx) { await widget.load(ctx); }, unit(ctx) { ctx.state.unit = isF(ctx) ? "celsius" : "fahrenheit"; } }, leftOut: { small: ["refresh"] },
  async load(ctx) {
    const r = await fetch("https://api.open-meteo.com/v1/forecast?latitude=" + PLACE.lat.toFixed(2) + "&longitude=" + PLACE.lon.toFixed(2)
      + "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min,weather_code,sunrise,sunset"
      + "&forecast_days=7&timezone=auto&timeformat=unixtime");
    if (!r.ok) throw new Error("HTTP " + r.status);
    const d = await r.json();
    ctx.state.w = { zone: d.timezone, temp: d.current.temperature_2m, code: d.current.weather_code, day: d.current.is_day === 1, rise: d.daily.sunrise[0] * 1000, set: d.daily.sunset[0] * 1000,
      hours: d.hourly.time.map((t, i) => ({ at: t * 1000, temp: d.hourly.temperature_2m[i], code: d.hourly.weather_code[i], day: d.hourly.is_day[i] === 1 })),
      days: d.daily.time.map((t, i) => ({ at: t * 1000, hi: d.daily.temperature_2m_max[i], lo: d.daily.temperature_2m_min[i], code: d.daily.weather_code[i] })) };
  },
  timeline(ctx) { const next = Math.ceil((ctx.now + 1000) / 3600000) * 3600000; return Array.from({ length: 6 }, (_, i) => ({ at: next + i * 3600000, state: {} })); },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, w = ctx.state.w, E = edge(ctx), fs = ctx.fontScale, F = isF(ctx), deg = c => (c == null ? "–" : Math.round(F ? c * 1.8 + 32 : c) + "°");
    const at = w ? w.hours.filter(h => h.at <= ctx.now).pop() ?? w.hours[0] : null, fresh = w && ctx.now - at.at < 3600000;
    const code = w ? (fresh ? at.code : w.code) : 2, day = w ? (fresh ? at.day : w.day) : true;
    const today = w ? w.days.filter(d => d.at <= ctx.now).pop() ?? w.days[0] : null, temp = w ? (fresh ? at.temp : w.temp) : 0;
    const key = !w || f !== "small" ? IconButton(M.align(Alignment.TopEnd).padding({ top: Math.max(8, E - 12), end: Math.max(8, E - 12) }).size(44), { onClick: action("refresh") }, Icon("arrowClockwise", M.size(20), { bold: true, tint: K.cyan, contentDescription: "更新" })) : null;
    // time, date with weekday, and the weather now lead every size, large
    const tz = { timeZone: "Asia/Tokyo" }, nowD = new Date(ctx.now);
    const md = new Intl.DateTimeFormat("ja-JP", { month: "long", day: "numeric", ...tz }).format(nowD), mdShort = new Intl.DateTimeFormat("ja-JP", { month: "numeric", day: "numeric", ...tz }).format(nowD);
    const wk = new Intl.DateTimeFormat("ja-JP", { weekday: "long", ...tz }).format(nowD), wkShort = new Intl.DateTimeFormat("ja-JP", { weekday: "short", ...tz }).format(nowD);
    const clockS = (room, most) => [72, 64, 56, 48, 40, 34, 28].find(s => s <= most && 5 * 0.62 * s * fs <= room) ?? 24;
    const clock = size => TextClock({ format24Hour: "H:mm", format12Hour: "h:mm", timeZone: "Asia/Tokyo", fontSize: size, fontWeight: Bold, color: K.ink });
    const dateLine = (size, short) => Row({ verticalAlignment: Alignment.Bottom, horizontalArrangement: Arrangement.spacedBy(6) },
      say(short ? mdShort : md, size, Bold, K.ink, M, { fontFeatureSettings: "tnum" }), say(short ? "(" + wkShort + ")" : wk, size, Bold, K.pink));
    const frame = (...kids) => Surface({ color: GROUND, contentColor: K.ink }, Box(M.fillMaxSize(), Canvas(M.size(W, H), d => paint(d, [scanlines(W, H)])), Column(M.fillMaxSize().padding(E), kids), key));
    if (!w) return frame(clock(clockS(W - 2 * E - 40, 48)), dateLine(15, W < 240), Spacer(M.height(6)), say(ctx.loadError ? "天気なし" : "天気を読込中", 15, Normal, K.soft), Spacer(M.weight(1)));
    const now = deg(temp) + (F ? "F" : "C"), unit = (m, ...kids) => Row(m.heightIn({ min: 32 }).widthIn({ min: 48 }).clickable(action("unit")).semantics({ contentDescription: F ? "摂氏で表示" : "華氏で表示" }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) }, kids);
    const hilo = "高" + deg(today.hi) + " 低" + deg(today.lo), line15 = (t, m = M) => say(t, 15, Normal, K.soft, m, { maxLines: 2 });
    // the weather now: a neon sign, the temperature, and its words
    // where the weather is: the place name beside or under the temperature
    const place = (size = 15) => say(PLACE.name, size, SemiBold, K.soft);
    const nowW = (R, most, room, inline = true) => Row(M.fillMaxWidth(), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(10) }, neon(code, R, !day),
      unit(M, hero(now, room - R - 10 - (inline ? 40 : 0), M, most)), inline ? place() : null);
    const hour = ms => new Intl.DateTimeFormat("ja-JP", { hour: "numeric", hourCycle: "h23", timeZone: w.zone }).format(new Date(ms)).replace(/\s/g, "");
    const next = w.hours.filter(h => h.at > ctx.now);
    const strip = (n, icons, from = 0) => Row(M.fillMaxWidth(), { horizontalArrangement: Arrangement.SpaceBetween }, next.slice(from, from + Math.min(n, Math.floor((W - 2 * E) / (44 * fs)))).map((h, j, all, i = from + j) => Column(M.semantics({ contentDescription: hour(h.at) + " " + word(h.code) + " " + deg(h.temp) }), { horizontalAlignment: Alignment.CenterHorizontally, verticalArrangement: Arrangement.spacedBy(4) },
      say(hour(h.at), 15, Normal, i ? K.soft : K.pink), icons ? neon(h.code, 20, !h.day, !i) : null, say(deg(h.temp), 15, SemiBold, i ? K.ink : K.cyan, M, { fontFeatureSettings: "tnum" }))));
    const list = (all, room, row, side = 14) => { const k = Math.min(all.length, fits(room, 38, ctx));
      return Column(M.fillMaxWidth().weight(1).background(K.box, RoundedCornerShape(16)).border(1, fade(K.cyan, 0.35), RoundedCornerShape(16)).padding({ horizontal: side, vertical: 12 }), LazyColumn(M.weight(1), items(all, { key: x => x.at }, x => Row(M.fillMaxWidth().fillParentMaxHeight(1 / k), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) }, row(x, x === all[0], W < 160 ? 13 : 15))))); };
    const days = w.days.filter(d => d.at >= today.at), low = Math.min(...days.map(d => d.lo)), span = Math.max(1, Math.max(...days.map(d => d.hi)) - low);
    const wd = (d, lit) => (lit ? "今日" : new Intl.DateTimeFormat("ja-JP", { weekday: "short", timeZone: w.zone }).format(new Date(d.at + 43200000)));
    const two = (a, b) => Math.round(F ? a * 1.8 + 32 : a) + "/" + Math.round(F ? b * 1.8 + 32 : b);
    // the next days side by side: weekday, sign, high/low
    const dayStrip = (n, icons) => Row(M.fillMaxWidth(), { horizontalArrangement: Arrangement.SpaceBetween }, days.slice(0, Math.min(n, Math.floor((W - 2 * E) / (40 * fs)))).map((d, i) => Column(M.semantics({ contentDescription: wd(d, !i) + " " + word(d.code) + " 最高" + deg(d.hi) + " 最低" + deg(d.lo) }), { horizontalAlignment: Alignment.CenterHorizontally, verticalArrangement: Arrangement.spacedBy(3) },
      say(wd(d, !i), 13, i ? Normal : SemiBold, i ? K.soft : K.pink), icons ? neon(d.code, 18, false, !i) : null, say(two(d.hi, d.lo), 13, SemiBold, i ? K.ink : K.pink, M, { fontFeatureSettings: "tnum" }))));
    const room = W - 2 * E, rule = HorizontalDivider({ thickness: 1, color: fade(K.cyan, 0.35) });
    if (f === "small") { const thin = W < 160 || fs > 1.2;
      return frame(clock(clockS(room, 48)), dateLine(thin ? 15 : 17, thin), Spacer(M.height(6)), nowW(thin ? 24 : 28, 28, room, !thin), thin ? place(13) : null,
        Spacer(M.weight(1)), H >= 190 && !thin ? [rule, Spacer(M.height(6)), dayStrip(4, false)] : null); }
    if (f === "wide" && H < 130) return frame(Row(M.fillMaxSize(), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(10) },
      clock(clockS(room * 0.38, 40)), Column(M.weight(1), say(mdShort, 15, Bold, K.ink), say(W >= 320 ? wk : "(" + wkShort + ")", 15, Bold, K.pink)), W < 320 ? null : neon(code, 28, !day), unit(M, Column(hero(now, 80, M, 28), place(13))), Spacer(M.width(28))));
    // wide and large: the clock with the date beside the weather; then the days
    const narrow = room < 290;
    const left = (most, ds) => Column(M.weight(1), clock(clockS(room * 0.55, most)), dateLine(narrow ? 15 : ds, narrow));
    const right = (R, most) => Column(M.padding({ top: 30 }), { horizontalAlignment: Alignment.End, verticalArrangement: Arrangement.spacedBy(2) },
      Row({ verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) }, neon(code, R, !day), unit(M, hero(now, room * 0.4 - R, M, most))), say(PLACE.name + "  " + word(code) + " " + hilo, 13, Normal, K.soft));
    if (f === "wide") return frame(Row(M.fillMaxWidth(), left(H < 160 ? 48 : 64, H < 160 ? 15 : 17), right(H < 160 ? 32 : 44, 34)), Spacer(M.weight(1)), H >= 175 ? [rule, Spacer(M.height(8)), dayStrip(7, W >= 330)] : null);
    // tall: the week as short, tight rows (weekday, sign, high/low)
    if (f === "tall") { const free = H - 2 * E - fs * (56 + 20 + 10 + 40 + 34) - 22, n = Math.max(1, Math.min(days.length, Math.floor(free / (24 * fs)))), rh = Math.min(32 * fs, free / n);
      return frame(clock(clockS(room, 48)), dateLine(17, room < 150), Spacer(M.height(10)), nowW(36, 34, room, false), say(PLACE.name + "  " + word(code) + " " + hilo, 13, Normal, K.soft, M, { maxLines: 2 }), Spacer(M.height(10)), rule, Spacer(M.height(4)),
        days.slice(0, n).map((d, i) => Row(M.fillMaxWidth().height(rh).semantics({ contentDescription: wd(d, !i) + " " + word(d.code) + " 最高" + deg(d.hi) + " 最低" + deg(d.lo) }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) },
          say(wd(d, !i), 13, i ? Normal : SemiBold, i ? K.ink : K.pink, M.width(30 * fs)), W < 170 ? null : neon(d.code, 16, false, !i), Spacer(M.weight(1)),
          say(two(d.hi, d.lo), 13, SemiBold, i ? K.ink : K.pink, M, { fontFeatureSettings: "tnum" }))), Spacer(M.weight(1))); }
    // large: the hours, then the week as one compact strip at the foot
    const tight = H < 340;
    return frame(Row(M.fillMaxWidth(), left(72, 20), right(52, 48)), Spacer(M.height(tight ? 8 : 14)), tight ? null : strip(6, true), H >= 400 ? [Spacer(M.height(12)), strip(6, true, 6)] : null, Spacer(M.weight(1)), rule, Spacer(M.height(8)), dayStrip(7, true));
  },
};
