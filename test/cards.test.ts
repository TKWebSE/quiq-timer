// 時間カードから計測を即開始するロジックのテスト。
import { test } from "node:test";
import assert from "node:assert/strict";
import { cardLabel, canStartFromCard, pressCard } from "../src/cards.ts";
import type { StartableTimer, TimeCard } from "../src/cards.ts";

const MINUTE = 60 * 1000;

/**
 * テスト用の偽タイマー。偽の時計で残り時間を数え、開始の呼び出しを記録する。
 * 計測ロジック本体と同じく、計測中・一時停止中は start を断る。
 */
class FakeTimer implements StartableTimer {
  status: "idle" | "running" | "paused" | "finished" = "idle";
  now = 0;
  endAt = 0;
  startCalls: number[] = [];

  getStatus() {
    return this.status;
  }

  start(durationMs: number): boolean {
    this.startCalls.push(durationMs);
    if (this.status === "running" || this.status === "paused") {
      return false;
    }
    this.status = "running";
    this.endAt = this.now + durationMs;
    return true;
  }

  remainingMs(): number {
    return Math.max(0, this.endAt - this.now);
  }
}

// 初期の並びは未決定のため、テスト用に例の時間を使う。
const exampleCards: TimeCard[] = [1, 3, 5, 10].map((m) => ({ durationMs: m * MINUTE }));
const threeMinutes = exampleCards[1];

test("完了条件1: 「3分」のカードを1回押すと、残り3分のカウントダウンが始まる", () => {
  const timer = new FakeTimer();
  assert.equal(pressCard(timer, threeMinutes), true);
  assert.equal(timer.getStatus(), "running");
  assert.equal(timer.remainingMs(), 3 * MINUTE);
  // 時間が進むと残りが減る(カウントダウンしている)。
  timer.now += 1000;
  assert.equal(timer.remainingMs(), 3 * MINUTE - 1000);
});

test("完了条件2: 計測中に別のカードを押しても、別タイマーに切り替わらない", () => {
  const timer = new FakeTimer();
  pressCard(timer, threeMinutes);
  timer.now += 1000;
  assert.equal(pressCard(timer, exampleCards[3]), false);
  // start は呼ばれず、元の計測がそのまま続く。
  assert.deepEqual(timer.startCalls, [3 * MINUTE]);
  assert.equal(timer.remainingMs(), 3 * MINUTE - 1000);
});

test("一時停止中も別のカードからは計測を始めない", () => {
  const timer = new FakeTimer();
  pressCard(timer, threeMinutes);
  timer.status = "paused";
  assert.equal(canStartFromCard(timer), false);
  assert.equal(pressCard(timer, exampleCards[0]), false);
  assert.deepEqual(timer.startCalls, [3 * MINUTE]);
});

test("終了後はカードから次の計測を始められる", () => {
  const timer = new FakeTimer();
  pressCard(timer, threeMinutes);
  timer.status = "finished";
  assert.equal(canStartFromCard(timer), true);
  assert.equal(pressCard(timer, exampleCards[2]), true);
  assert.equal(timer.remainingMs(), 5 * MINUTE);
});

test("カードの表示は数字と単位に分かれる", () => {
  assert.deepEqual(cardLabel(threeMinutes), { value: "3", unit: "分" });
  assert.deepEqual(cardLabel({ durationMs: 10 * MINUTE }), { value: "10", unit: "分" });
  assert.deepEqual(cardLabel({ durationMs: 90 * 1000 }), { value: "90", unit: "秒" });
});
