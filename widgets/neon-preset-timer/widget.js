// Neon Preset Timer: a countdown with preset keys (3, 5, 15, 20, 25, 30 min), a neon ring, minus, start and plus.
const M = Modifier, P = ColorProvider;
const T = {
  ground: Brush.verticalGradient([Color("#1C1236"), Color("#0B0816")]),
  ink: P("#FFFFFF", "#FFFFFF"), soft: P("#B9AEDB", "#A99FCB"),
  key: P("#231A44", "#1E163A"), keyEdge: P("#2C2352", "#271F49"), keySel: P("#3A2D70", "#3A2D70"), selEdge: P("#1EE8FF", "#1EE8FF"),
  tint: P("#1EE8FF", "#1EE8FF"), alert: P("#FF8FC8", "#FF8FC8"),
  stops: ["#1EE8FF", "#8A5CFF", "#D25CFF"], track: "#2C2352", tick: "#0B0816", alertHex: "#FF8FC8",
  goInk: P("#0B0816", "#0B0816"),
};
const PRESETS = [3, 5, 15, 20, 25, 30];

const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...more });
const heroSize = (value, room, most = 48) => [48, 34, 28].find(s => s <= most && [...String(value)].reduce((w, c) => w + (/[a-z .,:]/.test(c) ? 0.52 : 0.6), 0) * s <= room * 0.92) ?? 20;
const MIN = 60000, DEFAULT = 3;
const clock = ms => { const s = Math.max(0, Math.ceil(ms / 1000)); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); };
const GO = Brush.horizontalGradient(T.stops.map(c => Color(c)));
const thickOf = d => (d >= 160 ? 12 : d >= 100 ? 9 : 6);
const innerOf = d => d - 2 * (thickOf(d) + 5) - 8;

widget = {
  initialState: { total: DEFAULT, end: 0, paused: 0 },
  actions: {
    go(ctx) {
      const s = ctx.state;
      if (s.end > ctx.now) { s.paused = s.end - ctx.now; s.end = 0; }
      else if (s.end) { s.end = ctx.now + s.total * MIN; s.paused = 0; }
      else { s.end = ctx.now + (s.paused || s.total * MIN); s.paused = 0; }
    },
    // Minus and plus also clear a pause, so they start the length again.
    add(ctx, a) {
      const s = ctx.state;
      if (s.end > ctx.now) return;
      s.total = Math.min(99, Math.max(1, s.total + (a?.by ?? 1)));
      s.end = 0; s.paused = 0;
    },
    // A preset key sets that length and stops a running timer.
    set(ctx, a) { const s = ctx.state; s.total = a?.min ?? DEFAULT; s.end = 0; s.paused = 0; },
  },
  leftOut: { small: ["set"], wide: ["set"] },
  // While it runs: pictures ahead so the ring empties smoothly, and one at the end.
  timeline(ctx) {
    const end = ctx.state.end;
    if (!(end > ctx.now)) return [];
    const step = Math.max(5000, Math.ceil((end - ctx.now) / 29000) * 1000), out = [];
    for (let t = end; t > ctx.now && out.length < 30; t -= step) out.unshift({ at: t, state: {} });
    return out;
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, E = edge(ctx), s = ctx.state, full = s.total * MIN, fs = Math.min(ctx.fontScale, 1.5);
    const on = s.end > ctx.now, done = s.end > 0 && !on, paused = !on && !done && s.paused > 0;
    const flat = H < 160, small = ctx.size === "small", wide = ctx.size === "wide";
    const left = on ? s.end - ctx.now : done ? 0 : paused ? s.paused : full;
    const frac = done ? 1 : Math.max(0, Math.min(1, left / full)), value = clock(left);

    // Keys: raised neon keys.
    const key = (icon, says, onClick, tint, m = M, high = 44, enabled = true) =>
      Box(m.height(high).clip(RoundedCornerShape(12)).background(T.keyEdge).clickable(onClick, { enabled }).padding({ bottom: 3 }),
        Box(M.fillMaxSize().background(T.key, RoundedCornerShape(12)).alpha(enabled ? 1 : 0.35), { contentAlignment: Alignment.Center }, Icon(icon, M.size(20), { tint, bold: true, contentDescription: says })));
    const goIcon = on ? "pauseFilled" : done ? "arrowCounterClockwise" : "playFilled";
    const goSays = on ? "一時停止" : done ? "もう一度" : paused ? "再開" : "スタート";
    const disc = p => Box(M.size(p).clip(CircleShape).background(GO).clickable(action("go")).semantics({ contentDescription: goSays }), { contentAlignment: Alignment.Center },
      Icon(goIcon, M.size(p >= 48 ? 24 : 20), { tint: T.goInk, bold: true }));
    const goKey = (m, high, words = false) => Box(m.height(high).clip(RoundedCornerShape(12)).background(GO).clickable(action("go")).semantics({ contentDescription: goSays }), { contentAlignment: Alignment.Center },
      Row({ verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(6) }, Icon(goIcon, M.size(20), { tint: T.goInk, bold: true }), words ? say(goSays, 15, FontWeight.Bold, T.goInk) : null));
    const minus = (m, h) => key("minus", "1分減らす", action("add", { by: -1 }), T.tint, m, h, !on && s.total > 1);
    const plus = (m, h) => key("add", "1分増やす", action("add", { by: 1 }), T.tint, m, h, !on && s.total < 99);
    const row = (...kids) => Row(M.fillMaxWidth(), { horizontalArrangement: Arrangement.spacedBy(8), verticalAlignment: Alignment.CenterVertically }, kids);

    const timeOf = size => on
      ? Chronometer({ base: s.end, countDown: true, fontSize: size, fontWeight: FontWeight.Bold, color: T.ink })
      : say(value, size, FontWeight.Bold, done ? T.alert : T.ink, M, { fontFeatureSettings: "tnum" });
    const title = say("タイマー " + s.total + "分", 15, FontWeight.Normal, T.soft);

    // The ring: a gradient arc of the time left with a soft glow and HUD ticks.
    const art = (d, th0) => Canvas(M.size(d), dd => {
      const c = d / 2, th = th0 || thickOf(d), r = c - th / 2 - 5, at = { topLeft: Offset(c - r, c - r), size: Size(2 * r, 2 * r) };
      dd.drawCircle({ color: Color(T.track), radius: r, center: Offset(c, c), style: Stroke({ width: th }) });
      if (frac > 0.002) {
        const arc = (w, alpha) => dd.drawArc({ ...(done ? { color: Color(T.alertHex) } : { brush: Brush.linearGradient(T.stops.map(x => Color(x))) }), alpha, startAngle: -90, sweepAngle: 360 * frac, useCenter: false, ...at, style: Stroke({ width: w, cap: StrokeCap.Round }) });
        arc(th + 8, 0.2); arc(th, 1);
      }
      dd.drawCircle({ color: Color(T.tick), alpha: 0.5, radius: r, center: Offset(c, c), style: Stroke({ width: 1.2, pathEffect: PathEffect.dashPathEffect([1.2, Math.max(3, Math.PI * 2 * r / 60 - 1.2)]) }) });
    });
    const ring = (d, th, ...inside) => Box(M.size(d), { contentAlignment: Alignment.Center }, art(d, th),
      CompositionLocalProvider(LocalLayoutDirection.provides(LayoutDirection.Ltr), Column({ horizontalAlignment: Alignment.CenterHorizontally, verticalArrangement: Arrangement.spacedBy(8) }, inside)));
    const dial = d => ring(d, 0, timeOf(heroSize("00:00", innerOf(d) * 0.85 / fs, d >= 150 ? 48 : 34)));
    const root = body => Surface({ color: T.ground, contentColor: T.ink }, body);
    const bigTime = room => timeOf(heroSize("00:00", room / fs, 34));
    const bar = () => Box(M.fillMaxWidth().height(6).clip(CircleShape).background(Color(T.track)), Box(M.fillMaxWidth(frac).fillMaxHeight().background(done ? Color(T.alertHex) : GO)));

    if (flat) {
      const r = W - 2 * E - 2 * 36 - 44 - 3 * 8;
      return root(Row(M.fillMaxSize().padding({ horizontal: E }), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(8) },
        Box(M.weight(1), r >= 72 ? bigTime(r) : timeOf(17)), minus(M.width(36), 40), plus(M.width(36), 40), disc(44)));
    }

    if (small) {
      // The ring fills the widget; the time and minus / play / plus sit inside it.
      const room = W - 2 * E, d = Math.floor(Math.min(W, H) - 12), rin = d / 2 - 14;
      const tsz = [34, 28, 20].find(z => Math.hypot(2.92 * z * fs / 2, (1.2 * z * fs + 48) / 2) <= rin - 2);
      if (tsz && Math.hypot(64, 20) <= rin - 2) return root(Box(M.fillMaxSize(), { contentAlignment: Alignment.Center },
        ring(d, 6, timeOf(tsz), Row({ verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(8) }, on ? Spacer(M.size(32, 32)) : minus(M.width(32), 32), disc(40), on ? Spacer(M.size(32, 32)) : plus(M.width(32), 32)))));
      const three = room >= 3 * 32 + 16;
      return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(8) },
        Box(M.weight(1).fillMaxWidth(), { contentAlignment: Alignment.CenterStart }, bigTime(room)),
        three ? row(minus(M.weight(1), 40), goKey(M.weight(1), 40), plus(M.weight(1), 40))
          : [row(minus(M.weight(1), 36), plus(M.weight(1), 36)), goKey(M.fillMaxWidth(), 36)]));
    }
    if (wide) {
      const d = Math.max(90, Math.min(H - 2 * E, (W - 2 * E) * 0.42, W - 2 * E - 16 - 128)), col = W - 2 * E - d - 16, tall2 = H - 2 * E >= 20 * fs + 8 + 48;
      if (col < 128) return root(Row(M.fillMaxSize().padding(E), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(16) },
        Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(8) }, bigTime(W - 2 * E - 136), bar()),
        Column(M.width(120), row(minus(M.width(32), 48), goKey(M.weight(1), 48), plus(M.width(32), 48)))));
      return root(Row(M.fillMaxSize().padding(E), { verticalAlignment: Alignment.CenterVertically, horizontalArrangement: Arrangement.spacedBy(16) },
        dial(d), Column(M.weight(1).fillMaxHeight(), { verticalArrangement: Arrangement.spacedBy(12, Alignment.CenterVertically) },
          tall2 ? title : null, row(minus(M.width(44), 48), goKey(M.weight(1), 48, col - 104 >= 110), plus(M.width(44), 48)))));
    }

    // Tall and large: title, the ring, the preset keys, then minus / start / plus.
    const room = W - 2 * E, inH = H - 2 * E;
    const cols = (room - 40) / 6 >= 44 ? 6 : (room - 16) / 3 >= 34 ? 3 : 2, chipW = (room - (cols - 1) * 8) / cols;
    const ch = cols === 6 ? 40 : cols === 3 ? 36 : 32, rowsN = 6 / cols, presetH = rowsN * ch + (rowsN - 1) * 8, kh = cols === 2 ? 32 : 36;
    const chip = mins => {
      const sel = s.total === mins;
      return Box(M.weight(1).height(ch).clip(RoundedCornerShape(12)).background(sel ? T.selEdge : T.keyEdge).clickable(action("set", { min: mins })).padding({ bottom: 3 }),
        Box(M.fillMaxSize().background(sel ? T.keySel : T.key, RoundedCornerShape(12)).semantics({ contentDescription: mins + "分" + (sel ? "、選択中" : "") }), { contentAlignment: Alignment.Center },
          say(chipW >= 52 ? mins + "分" : mins, 15, sel ? FontWeight.Bold : FontWeight.SemiBold, sel ? T.tint : T.soft)));
    };
    const presets = Column(M.fillMaxWidth(), { verticalArrangement: Arrangement.spacedBy(8) }, Array.from({ length: rowsN }, (_, i) => row(...PRESETS.slice(i * cols, i * cols + cols).map(chip))));
    const fullKeys = room >= 2 * 48 + 16 + 72;
    let keys = fullKeys ? row(minus(M.width(48), 48), goKey(M.weight(1), 48, room - 112 >= 110), plus(M.width(48), 48))
      : [row(minus(M.weight(1), kh), plus(M.weight(1), kh)), goKey(M.fillMaxWidth(), kh)];
    let keysH = fullKeys ? 48 : 2 * kh + 8, withTitle = true;
    let hero = inH - 20 * fs - presetH - keysH - 36;
    if (hero < 56) {
      withTitle = false;
      if (fullKeys) { keys = row(minus(M.width(44), 40), goKey(M.weight(1), 40), plus(M.width(44), 40)); keysH = 40; }
      hero = inH - presetH - keysH - 24;
    }
    const d = Math.min(room, hero) - 4;
    const heroNode = d >= 110 ? dial(d) : hero >= 56 ? Column(M.fillMaxWidth(), { verticalArrangement: Arrangement.spacedBy(8) }, bigTime(room), bar()) : bigTime(room);
    return root(Column(M.fillMaxSize().padding(E), { verticalArrangement: Arrangement.spacedBy(12) },
      withTitle ? title : null, Box(M.weight(1).fillMaxWidth(), { contentAlignment: Alignment.Center }, heroNode), presets,
      Column(M.fillMaxWidth(), { verticalArrangement: Arrangement.spacedBy(8) }, keys)));
  },
};
