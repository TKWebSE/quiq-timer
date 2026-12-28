const M = Modifier, { Normal, SemiBold, Bold, ExtraBold } = FontWeight, middle = Alignment.CenterVertically;
// neon on black, the same set as the weather widget
const K = { ink: "#F2FBFF", soft: "#9AA6BF", box: "#121624", edge: "#2A3350", cyan: "#2EF2FF", pink: "#FF6EDB", track: "#1E2436" };
// half see-through black: the wallpaper shows through, the neon still reads
const GROUND = Brush.verticalGradient([Color(0xD90E1120), Color(0xE605060A)]);
// the currencies that a tap steps through; unit is how many of it the rate counts in yen
const CUR = [{ c: "USD", n: "ドル円", u: 1 }, { c: "EUR", n: "ユーロ円", u: 1 }, { c: "GBP", n: "ポンド円", u: 1 }];

const fade = (color, alpha) => (typeof color === "string" ? Color(color) : color).copy({ alpha });
const line = (width = 2, dash, cap = StrokeCap.Round) => ({ style: Stroke({ width, cap, ...(dash ? { pathEffect: PathEffect.dashPathEffect(dash) } : {}) }) });
const draw = (steps, w, h, color, more) => d => d.drawPath({ path: Path(steps.map(([k, ...v]) => k + v.map((n, i) => Math.round(n * (i % 2 ? h : w) * 100) / 100).join(" ")).join("")), color, ...more });
const tube = (d, w, h, color, lw = 3.5) => [[lw + 14, 0.1], [lw + 6, 0.25], [lw, 1]].map(([k, alpha]) => draw(d, w, h, color, { alpha, ...line(k) }));
const scanlines = (w, h, gap = 4, color = Color(0x0FFFFFFF)) => { const p = Math.max(gap, 2, h / 98), d = []; for (let y = p / 2; y < h; y += p) d.push(["M", 0, y / h], ["L", 1, y / h]); return draw(d, w, h, color, line(p / 2, null, StrokeCap.Butt)); };
const paint = (d, parts) => parts.flat(20).forEach(part => part && part(d));

const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...(more?.maxLines > 1 && size < 20 ? { lineHeight: size * 1.3 } : {}), ...more });
const heroSize = (value, room, most = 48) => [56, 48, 40, 34, 28].find(s => s <= most && [...String(value)].reduce((w, c) => w + (/[0-9]/.test(c) ? 0.55 : /[.,:]/.test(c) ? 0.3 : c > '\u2E7F' ? 1 : 0.6), 0) * s <= room * 0.92) ?? 22;
const hero = (value, room, m = M, most = 48) => say(value, heroSize(value, room, most), ExtraBold, K.cyan, m, { fontFamily: FontFamily.Condensed, fontFeatureSettings: "tnum" });
const well = (m, ...kids) => Column(m.background(K.box, RoundedCornerShape(16)).border(1, fade(K.cyan, 0.35), RoundedCornerShape(16)).padding({ horizontal: 14, vertical: 12 }), ...kids);
const isoDay = ms => new Date(ms).toISOString().slice(0, 10);
const signed = d => (d >= 0 ? "+" : "−") + Math.abs(d).toFixed(2);
const tone = d => (d == null ? K.soft : d >= 0 ? K.cyan : K.pink);
const codes = CUR.map(x => x.c).join(",");

widget = {
  initialState: { sr: null, cur: 0 },
  refreshMinutes: 60,
  actions: {
    async refresh(ctx) { await widget.load(ctx); },
    next(ctx) { ctx.state.cur = ((ctx.state.cur ?? 0) + 1) % CUR.length; },
  },
  leftOut: { small: ["refresh"] },
  async load(ctx) {
    try {
      const from = isoDay(Math.floor(ctx.now / 86400000) * 86400000 - 50 * 86400000);
      const r = await fetch("https://api.frankfurter.dev/v1/" + from + "..?base=JPY&symbols=" + codes);
      if (!r.ok) throw new Error("HTTP " + r.status);
      const d = await r.json();
      // the API gives each currency per 1 yen: turn it into yen per unit of the currency
      const sr = Object.keys(d.rates).sort().map(k => ({ d: k, r: Object.fromEntries(CUR.filter(x => d.rates[k][x.c] > 0).map(x => [x.c, Math.round(x.u / d.rates[k][x.c] * 1e4) / 1e4])) }));
      if (!sr.length) throw new Error("no rates");
      ctx.state.sr = sr.slice(-34);
    } catch (e) {
      const r = await fetch("https://open.er-api.com/v6/latest/JPY");
      if (!r.ok) throw new Error("HTTP " + r.status);
      const d = await r.json();
      if (!d?.rates) throw new Error("no rate");
      const day = isoDay((d.time_last_update_unix ?? ctx.now / 1000) * 1000);
      const row = { d: day, r: Object.fromEntries(CUR.filter(x => d.rates[x.c] > 0).map(x => [x.c, Math.round(x.u / d.rates[x.c] * 1e4) / 1e4])) };
      const old = (ctx.state.sr ?? []).filter(x => x.d !== day);
      ctx.state.sr = [...old, row].sort((a, b) => (a.d < b.d ? -1 : 1)).slice(-34);
    }
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, E = edge(ctx), cur = CUR[(ctx.state.cur ?? 0) % CUR.length];
    const fx = (ctx.state.sr ?? []).filter(p => typeof p.r[cur.c] === "number").map(p => ({ d: p.d, v: p.r[cur.c] }));
    const last = fx.length ? fx[fx.length - 1] : null, prev = fx.length > 1 ? fx[fx.length - 2] : null;
    const diff = last && prev ? last.v - prev.v : null, chg = diff == null ? "" : signed(diff);
    const agoV = days => { if (!last) return null; const t = Date.parse(last.d) - days * 86400000, x = fx.find(p => Date.parse(p.d) >= t); return x && x !== last ? last.v - x.v : null; };
    const week = agoV(7), month = agoV(30);
    const rate = last ? last.v.toFixed(2) + "円" : "読込中";
    const refresh = m => IconButton(m.size(44), { onClick: action("refresh") }, Icon("arrowClockwise", M.size(20), { bold: true, tint: K.cyan, contentDescription: "更新" }));
    const key = f !== "small" ? refresh(M.align(Alignment.TopEnd).padding({ top: Math.max(8, E - 12), end: Math.max(8, E - 12) })) : null;
    const pad = { horizontal: E };
    // the currency is a lit pill: a tap steps to the next one
    const low = f === "tall" && W < 220, pw = Math.min(112, W - 2 * E - (key && !low && f !== "wide" ? 48 : 0));
    const pill = Row(M.width(pw).heightIn({ min: 36 }).clip(CircleShape).border(1, fade(K.pink, 0.6), CircleShape).clickable(action("next")).padding({ start: 12, end: 8 }).semantics({ contentDescription: cur.n + "、タップで通貨を切り替え" }),
      { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(2) }, say(cur.n, 15, SemiBold, K.pink, M.weight(1), { autoSize: TextAutoSize.StepBased({ minFontSize: 11, maxFontSize: 15 }) }), Icon("caretRight", M.size(16), { bold: true, tint: K.pink }));
    const head = (room, gap = 0, most = 48) => Column(M.padding({ ...pad, top: low ? 52 : E - 6 }), pill, Spacer(M.height(4)), last ? hero(rate, room, M, most) : say(rate, 28, Bold, K.ink),
      chg ? say("前日比 " + chg, 15, SemiBold, tone(diff), M, { fontFeatureSettings: "tnum" }) : null);
    // the neon line: the rate of the last weeks, as a glowing tube that runs to the edges
    const shown = fx.slice(-30), vals = shown.map(x => x.v), lo = vals.length ? Math.min(...vals) : 0, hi = vals.length ? Math.max(...vals) : 0;
    const curve = m => {
      if (vals.length < 2) return Box(m, { contentAlignment: Alignment.BottomStart }, Box(M.fillMaxWidth().height(3).background(fade(K.cyan, 0.5))));
      const span = Math.max(hi - lo, 0.01), y = v => 0.12 + 0.76 * (1 - (v - lo) / span), x = i => i / (vals.length - 1);
      const steps = vals.map((v, i) => [i ? "L" : "M", x(i), y(v)]), area = [...steps, ["L", 1, 1], ["L", 0, 1], ["Z"]];
      return Canvas(m.semantics({ contentDescription: "30日の推移、高値 " + hi.toFixed(2) + "、安値 " + lo.toFixed(2) }), { viewport: [100, 60], contentScale: ContentScale.FillBounds }, d => paint(d, [
        draw(area, 100, 60, Brush.verticalGradient([fade(K.cyan, 0.22), fade(K.cyan, 0)])), tube(steps, 100, 60, K.cyan, 2.5)]));
    };
    const md = s => +s.slice(5, 7) + "/" + +s.slice(8, 10);
    const range = vals.length > 1 ? say(md(shown[0].d) + "–" + md(last.d) + " 高 " + hi.toFixed(2) + " 安 " + lo.toFixed(2), 13, Normal, K.soft, M.padding({ ...pad, top: 8 }), { maxLines: 3, fontFeatureSettings: "tnum" }) : null;
    const root = (...kids) => Surface({ color: GROUND, contentColor: K.ink }, Box(M.fillMaxSize(), Canvas(M.size(W, H), d => paint(d, [scanlines(W, H)])), Column(M.fillMaxSize(), kids), key));

    if (f === "small") return root(head(W - 2 * E), Spacer(M.height(8)), curve(M.fillMaxWidth().weight(1)));
    if (f === "wide" && H < 130) return Surface({ color: GROUND, contentColor: K.ink }, Row(M.fillMaxSize().padding({ start: E, end: 8 }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) },
      Column(M.weight(1), pill, last ? hero(rate, W / 2, M, 28) : say(rate, 20, Bold, K.ink)),
      chg ? say(chg, 17, SemiBold, tone(diff), M, { fontFeatureSettings: "tnum" }) : null, refresh(M.size(40))));
    const stat = (name, v) => v != null ? Row({ verticalAlignment: Alignment.Bottom, horizontalArrangement: Arrangement.spacedBy(6) }, say(name, 13, Normal, K.soft), say(signed(v), 15, SemiBold, tone(v), M, { fontFeatureSettings: "tnum" })) : null;
    if (f === "wide") return root(Row(M.fillMaxWidth(), Column(M.weight(1), head(W / 2 - E, 0, H < 160 ? 34 : 48)),
      Column(M.padding({ end: E, top: E + 32 }), { horizontalAlignment: Alignment.End, verticalArrangement: Arrangement.spacedBy(6) }, stat("1週間", week), stat("1か月", month))),
      H < 150 ? Spacer(M.weight(1)) : range, H < 150 ? null : curve(M.fillMaxWidth().weight(1).padding({ top: 6 })));
    if (f === "tall") return root(head(W - 2 * E - 28, 0), range, curve(M.fillMaxWidth().weight(1).padding({ top: 6 })));
    // large: the change over a week and a month, and the span, in a lit box
    const cell = (name, v, plain) => Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(4) }, say(name, 13, Normal, K.soft), say(plain ?? (v == null ? "–" : signed(v)), 17, SemiBold, plain ? K.ink : tone(v), M, { fontFeatureSettings: "tnum" }));
    const stats = last ? well(M.padding({ ...pad, top: 12 }).fillMaxWidth(), Row(M.fillMaxWidth(), { horizontalArrangement: Arrangement.spacedBy(8) },
      cell("1週間", week), cell("1か月", month), W >= 320 ? cell("高値", null, hi.toFixed(2)) : null, W >= 320 ? cell("安値", null, lo.toFixed(2)) : null)) : null;
    const span = W >= 320 && vals.length > 1 ? say(md(shown[0].d) + "–" + md(last.d) + " の推移", 13, Normal, K.soft, M.padding({ ...pad, top: 8 })) : range;
    return root(head(W - 2 * E, 0), stats, span, curve(M.fillMaxWidth().weight(1).padding({ top: 6 })));
  },
};
