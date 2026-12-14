// 時間カード一覧と「カードを押したら即開始」のロジック(画面に依存しない部分)。
//
// 対応環境(Windows・スマホ・Web など)が未決定のため、カードの見た目や
// 押せないときの見せ方は実装していない。対応環境が決まってから画面側で扱う。
// 初期に並べるカードの時間も未決定のため、ここでは決め打ちせず外から受け取る。

/** 一覧に並べる時間カード1枚分の情報。 */
export interface TimeCard {
  /** このカードで計測する時間(ミリ秒)。1 以上の有限な値。 */
  durationMs: number;
}

/** カードに表示する文字。数字を大きく、単位を添えて表示するために分けて持つ。 */
export interface CardLabel {
  /** 大きく表示する数字(例: "3")。 */
  value: string;
  /** 数字に添える単位(例: "分")。 */
  unit: string;
}

/**
 * カードから操作するタイマーに必要な最小限の機能。
 * 計測ロジック本体(CountdownTimer など)がこの形を満たせばそのまま渡せる。
 */
export interface StartableTimer {
  /** 現在の状態。計測中・一時停止中は別の計測を始めない判定に使う。 */
  getStatus(): "idle" | "running" | "paused" | "finished";
  /** 指定した時間で計測を始める。始めた場合は true。 */
  start(durationMs: number): boolean;
}

const MS_PER_SECOND = 1000;
const MS_PER_MINUTE = 60 * MS_PER_SECOND;

/**
 * カードの時間を、数字と単位に分けた表示用の文字にする。
 * 分で割り切れる時間は「分」、それ以外は「秒」で表す(例: 180000 → 3 分)。
 */
export function cardLabel(card: TimeCard): CardLabel {
  if (card.durationMs % MS_PER_MINUTE === 0) {
    return { value: String(card.durationMs / MS_PER_MINUTE), unit: "分" };
  }
  // 1 秒未満の端数は表示上切り上げ、0 秒と見えないようにする。
  return { value: String(Math.ceil(card.durationMs / MS_PER_SECOND)), unit: "秒" };
}

/**
 * カードが押されたときの処理。確認や別の開始操作を挟まず、その時間で計測を始める。
 * 計測中・一時停止中は、別のカードからは計測を始めない(タイマーは1つだけ)。
 * @returns 計測を始めた場合は true
 */
export function pressCard(timer: StartableTimer, card: TimeCard): boolean {
  if (!canStartFromCard(timer)) {
    return false;
  }
  return timer.start(card.durationMs);
}

/**
 * 今カードを押して計測を始められるかを返す。
 * 画面側でカードの見せ方を変える場合に使う(見せ方自体は未決定)。
 */
export function canStartFromCard(timer: StartableTimer): boolean {
  const status = timer.getStatus();
  return status !== "running" && status !== "paused";
}
