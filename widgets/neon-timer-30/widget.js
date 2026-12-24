// Neon Timer 30: a countdown that starts at 30 minutes. A neon ring holds the time and the play key; minus, plus and reset sit below.
const M = Modifier, P = ColorProvider;
const T = {
  ground: Brush.verticalGradient([Color("#1C1236"), Color("#0B0816")]),
  ink: P("#FFFFFF", "#FFFFFF"), soft: P("#B9AEDB", "#A99FCB"),
  key: P("#231A44", "#1E163A"), keyEdge: P("#2C2352", "#271F49"),
  tint: P("#1EE8FF", "#1EE8FF"), resetTint: P("#D9A6FF", "#D9A6FF"), alert: P("#FF8FC8", "#FF8FC8"),
  stops: ["#1EE8FF", "#8A5CFF", "#D25CFF"], track: "#2C2352", tick: "#0B0816", alertHex: "#FF8FC8",
  goInk: P("#0B0816", "#0B0816"), bit: false,
};

const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const FONT = T.bit ? FontFamily.Monospace : FontFamily.Default;
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, fontFamily: FONT, ...more });
const heroSize = (value, room, most = 48) => [48, 34, 28].find(s => s <= most && [...String(value)].reduce((w, c) => w + (T.bit ? 0.65 : /[a-z .,:]/.test(c) ? 0.52 : 0.6), 0) * s <= room * 0.92) ?? 20;
const MIN = 60000, DEFAULT = 30;
const clock = ms => { const s = Math.max(0, Math.ceil(ms / 1000)); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); };
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
const mix = (a, b, t) => "#" + hex(a).map((v, i) => Math.round(v + (hex(b)[i] - v) * t).toString(16).padStart(2, "0")).join("");
const GO = Brush.horizontalGradient(T.stops.map(c => Color(c)));
const blockOf = d => Math.max(6, Math.min(14, Math.round(d * 0.075)));
const thickOf = d => (d >= 160 ? 12 : d >= 100 ? 9 : 6);
const innerOf = d => (T.bit ? d - 2 * (blockOf(d) + 4) - 8 : d - 2 * (thickOf(d) + 5) - 8);

widget = {
  initialState: { total: DEFAULT, end: 0, paused: 0 },
  actions: {
    go(ctx) {
      const s = ctx.state;
      if (s.end > ctx.now) { s.paused = s.end - ctx.now; s.end = 0; }
      else if (s.end) { s.end = ctx.now + s.total * MIN; s.paused = 0; }
      else { s.end = ctx.now + (s.paused || s.total * MIN); s.paused = 0; }
    },
    reset(ctx) { ctx.state.end = 0; ctx.state.paused = 0; },
    add(ctx, a) {
      const s = ctx.state;
      if (s.end > ctx.now) return;
      s.total = Math.min(99, Math.max(1, s.total + (a?.by ?? 1)));
      s.end = 0; s.paused = 0;
    },
  },
  // While it runs: pictures ahead so the ring empties smoothly, and one at the end.
  timeline(ctx) {
    const end = ctx.state.end;
    if (!(end > ctx.now)) return [];
    const step = Math.max(5000, Math.ceil((end - ctx.now) / 44000) * 1000), out = [];
    for (let t = end; t > ctx.now && out.length < 45; t -= step) out.unshift({ at: t, state: {} });
    return out;
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, E = edge(ctx), s = ctx.state, full = s.total * MIN, fs = Math.min(ctx.fontScale, 1.5);
    const on = s.end > ctx.now, done = s.end > 0 && !on, paused = !on && !done && s.paused > 0;
    const flat = H < 160, small = ctx.size === "small", large = ctx.size === "large", wide = ctx.size === "wide";
    const left = on ? s.end - ctx.now : done ? 0 : paused ? s.paused : full;
    const frac = done ? 1 : Math.max(0, Math.min(1, left / full)), value = clock(left);

    // Keys: raised neon keys (square pixel keys in the 8-bit look).
    const key = (icon, says, onClick, tint, m = M, high = 44, enabled = true) => T.bit
      ? Box(m.height(high).background(Color("#000000")).border(3, Color(enabled ? "#FFFFFF" : "#666666")).clickable(onClick, { enabled }), { contentAlignment: Alignment.Center }, Icon(icon, M.size(20), { tint: enabled ? tint : T.soft, bold: true, contentDescription: says }))
      : Box(m.height(high).clip(RoundedCornerShape(12)).background(T.keyEdge).clickable(onClick, { enabled }).padding({ bottom: 3 }),
        Box(M.fillMaxSize().background(T.key, RoundedCornerShape(12)).alpha(enabled ? 1 : 0.35), { contentAlignment: Alignment.Center }, Icon(icon, M.size(20), { tint, bold: true, contentDescription: says })));
    const goIcon = on ? "pauseFilled" : done ? "arrowCounterClockwise" : "playFilled";
    const goSays = on ? "一時停止" : done ? "もう一度" : paused ? "再開" : "スタート";
    const disc = (p, m = M) => Box(m.size(p).clip(T.bit ? RectangleShape : CircleShape).background(T.bit ? Color("#FFFFFF") : GO).clickable(action("go")).semantics({ contentDescription: goSays }), { contentAlignment: Alignment.Center },
      Icon(goIcon, M.size(p >= 48 ? 24 : 20), { tint: T.goInk, bold: true }));
    const goKey = (m, high, words = false) => Box(m.height(high).clip(T.bit ? RectangleShape : RoundedCornerShape(12)).background(T.bit ? Color("#FFFFFF") : GO).clickable(action("go")).semantics({ contentDescription: goSays }), { contentAlignment: Alignment.Center },
      Row({ verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(6) }, Icon(goIcon, M.size(20), { tint: T.goInk, bold: true }), words ? say(goSays, 15, FontWeight.Bold, T.goInk) : null));
    // As on the page: minus, start, plus in one row, and a wide reset under them.
    const pad = (room, high, rh) => room >= 2 * high + 16 + 72
      ? [row(minus(M.width(high), high), goKey(M.weight(1), high, room - 2 * high - 16 >= 110), plus(M.width(high), high)), resetWide(rh)]
      : [row(minus(M.weight(1), 40), plus(M.weight(1), 40)), goKey(M.fillMaxWidth(), high), resetWide(rh)];
    const resetWide = h => T.bit
      ? Box(M.fillMaxWidth().height(h).background(Color("#000000")).border(3, Color("#FFFFFF")).clickable(action("reset")).semantics({ contentDescription: "リセット" }), { contentAlignment: Alignment.Center }, Icon("arrowCounterClockwise", M.size(20), { tint: T.resetTint, bold: true }))
      : Box(M.fillMaxWidth().height(h).clip(RoundedCornerShape(12)).background(T.keyEdge).clickable(action("reset")).padding({ bottom: 3 }),
        Row(M.fillMaxSize().background(T.key, RoundedCornerShape(12)).semantics({ contentDescription: "リセット" }), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.Center },
          Icon("arrowCounterClockwise", M.size(20), { tint: T.resetTint, bold: true }), Spacer(M.width(6)), say("リセット", 15, FontWeight.SemiBold, T.resetTint)));
    const minus = (m, h) => key("minus", "1分減らす", action("add", { by: -1 }), T.tint, m, h, !on && s.total > 1);
    const plus = (m, h) => key("add", "1分増やす", action("add", { by: 1 }), T.tint, m, h, !on && s.total < 99);
    const reset = (m, h) => key("arrowCounterClockwise", "リセット", action("reset"), T.resetTint, m, h);
    const row = (...kids) => Row(M.fillMaxWidth(), { horizontalArrangement: Arrangement.spacedBy(8), verticalAlignment: Alignment.CenterVertically }, kids);

    const timeOf = size => on
      ? Chronometer({ base: s.end, countDown: true, fontSize: size, fontWeight: FontWeight.Bold, color: T.ink, fontFamily: FONT })
      : say(value, size, FontWeight.Bold, done ? T.alert : T.ink, M, { fontFeatureSettings: "tnum" });
    const title = say("タイマー " + s.total + "分", 15, FontWeight.Normal, T.soft);

    // The ring: a gradient arc of the time left with a soft glow and HUD ticks (8-bit: square blocks that go out).
    const art = (d, th0) => Canvas(M.size(d), dd => {
      const c = d / 2;
      if (T.bit) {
        const N = 28, q = blockOf(d), R = c - q / 2 - 2, lit = Math.ceil(frac * N - 1e-6);
        for (let i = 0; i < N; i++) {
          const a = (i / N) * 2 * Math.PI - Math.PI / 2;
          dd.drawRect({ color: Color(i < lit ? (done ? T.alertHex : mix(T.stops[0], T.stops[1], i / (N - 1))) : T.track), topLeft: Offset(c + R * Math.cos(a) - q / 2, c + R * Math.sin(a) - q / 2), size: Size(q, q) });
        }
        return;
      }
      const th = th0 || thickOf(d), r = c - th / 2 - 5, at = { topLeft: Offset(c - r, c - r), size: Size(2 * r, 2 * r) };
      dd.drawCircle({ color: Color(T.track), radius: r, center: Offset(c, c), style: Stroke({ width: th }) });
      if (frac > 0.002) {
        const arc = (w, alpha) => dd.drawArc({ ...(done ? { color: Color(T.alertHex) } : { brush: Brush.linearGradient(T.stops.map(x => Color(x))) }), alpha, startAngle: -90, sweepAngle: 360 * frac, useCenter: false, ...at, style: Stroke({ width: w, cap: StrokeCap.Round }) });
        arc(th + 8, 0.2); arc(th, 1);
      }
      dd.drawCircle({ color: Color(T.tick), alpha: 0.5, radius: r, center: Offset(c, c), style: Stroke({ width: 1.2, pathEffect: PathEffect.dashPathEffect([1.2, Math.max(3, Math.PI * 2 * r / 60 - 1.2)]) }) });
    });
    const ring = (d, th, ...inside) => Box(M.size(d), { contentAlignment: Alignment.Center }, art(d, th),
      CompositionLocalProvider(LocalLayoutDirection.provides(LayoutDirection.Ltr), Column({ horizontalAlignment: Alignment.CenterHorizontally, verticalArrangement: Arrangement.spacedBy(6) }, inside)));
    // A dial: the time alone inside the ring, as on the page.
    const dial = d => ring(d, 0, timeOf(heroSize("00:00", innerOf(d) * 0.85 / fs, d >= 150 ? 48 : 34)));
    // Large and high tall: when it ends, and the set length, on a dark panel.
    const ends = on ? new Intl.DateTimeFormat(ctx.locale, { hour: "numeric", minute: "2-digit", timeZone: ctx.timeZone }).format(new Date(s.end)) : "--:--";
    const info = () => Row(M.fillMaxWidth().height(52).background(T.key, T.bit ? RectangleShape : RoundedCornerShape(12)).padding({ horizontal: 12 }), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(8) },
      Column(M.weight(1), say("終了", 13, FontWeight.Normal, T.soft), say(ends, 15, FontWeight.SemiBold, T.tint, M, { fontFeatureSettings: "tnum" })),
      W - 2 * E >= 180 ? Column(M.weight(1), say("設定", 13, FontWeight.Normal, T.soft), say(s.total + "分", 15, FontWeight.SemiBold, T.resetTint, M, { fontFeatureSettings: "tnum" })) : null);
    const root = body => Surface({ color: T.ground, contentColor: T.ink }, body);
    const bigTime = room => timeOf(heroSize("00:00", room / fs, 34));
    const bar = () => Box(M.fillMaxWidth().height(6).clip(CircleShape).background(Color(T.track)), Box(M.fillMaxWidth(frac).fillMaxHeight().background(done ? Color(T.alertHex) : GO)));

    if (flat) return root(Row(M.fillMaxSize().padding({ horizontal: E }), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(8) },
      Box(M.weight(1), W - 2 * E - 3 * 36 - 44 - 4 * 8 >= 72 ? bigTime(W - 2 * E - 3 * 36 - 44 - 4 * 8) : timeOf(17)), minus(M.width(36), 40), plus(M.width(36), 40), reset(M.width(36), 40), disc(44)));

    if (small) {
      // The ring fills the widget; the time, minus / play / plus and reset all sit inside it.
      const room = W - 2 * E, d = Math.floor(Math.min(W, H) - 12), rin = T.bit ? d / 2 - blockOf(d) - 4 : d / 2 - 14;
      const unit = T.bit ? 3.25 : 2.92, tsz = [34, 28, 20].find(z => Math.hypot(unit * z * fs / 2, (1.2 * z * fs + 84) / 2) <= rin - 2);
      if (tsz && Math.hypot(60, 24) <= rin - 2) return root(Box(M.fillMaxSize(), { contentAlignment: Alignment.Center },
        ring(d, 6, timeOf(tsz), Row({ verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(8) }, minus(M.width(32), 32), disc(40), plus(M.width(32), 32)), on || done || paused ? reset(M.width(48), 32) : Spacer(M.size(48, 32)))));
      const four = room >= 4 * 32 + 24;
      return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(6) },
        Box(M.weight(1).fillMaxWidth(), { contentAlignment: Alignment.CenterStart }, bigTime(room)),
        four ? row(minus(M.weight(1), 40), plus(M.weight(1), 40), reset(M.weight(1), 40), goKey(M.weight(1), 40))
          : [row(minus(M.weight(1), 36), plus(M.weight(1), 36)), row(reset(M.weight(1), 36), goKey(M.weight(1), 36))]));
    }
    if (wide) {
      // The ring takes the full height at left; title and keys sit together, centred, at right.
      const d = Math.max(90, Math.min(H - 2 * E, (W - 2 * E) * 0.42, W - 2 * E - 16 - 128)), col = W - 2 * E - d - 16, tall2 = H - 2 * E >= 20 * fs + 8 + 44 + 8 + 36;
      if (col < 128) return root(Row(M.fillMaxSize().padding(E), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(16) },
        Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(8) }, bigTime(W - 2 * E - 136), bar()),
        Column(M.width(120), { verticalArrangement: Arrangement.spacedBy(8) }, row(minus(M.width(32), 44), goKey(M.weight(1), 44), plus(M.width(32), 44)), resetWide(36))));
      return root(Row(M.fillMaxSize().padding(E), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(16) },
        dial(d), Column(M.weight(1).fillMaxHeight(), { verticalArrangement: Arrangement.spacedBy(8, Alignment.CenterVertically) },
          tall2 ? title : null, row(minus(M.width(40), 44), goKey(M.weight(1), 44, col - 96 >= 110), plus(M.width(40), 44)), resetWide(36))));
    }
    // Tall and large: the ring takes the height, the keys sit under it; large adds the end time.
    const room = W - 2 * E, one = room >= 2 * 48 + 16 + 72, more = (large && H >= 360) || H >= 400;
    const keysH = one ? 48 + 8 + 40 : 40 + 8 + 48 + 8 + 40;
    const d = Math.max(60, Math.min(room, H - 2 * E - 20 * fs - 12 - keysH - 12 - (more ? 52 + 12 : 0)) - 8);
    const hero = d >= 110 ? dial(d) : Column(M.fillMaxWidth(), { verticalArrangement: Arrangement.spacedBy(8) }, bigTime(room), bar());
    return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(12) },
      title, Box(M.weight(1).fillMaxWidth(), { contentAlignment: Alignment.Center }, hero), more ? info() : null,
      Column(M.fillMaxWidth(), { verticalArrangement: Arrangement.spacedBy(8) }, pad(room, 48, 40))));
  },
};
