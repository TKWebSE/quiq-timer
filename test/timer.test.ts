// CountdownTimer の単体テスト。
// 偽の時計と予約の仕組みを使い、実時間を待たずに時間を進めて確かめる。

import { test } from "node:test";
import assert from "node:assert/strict";
import { CountdownTimer, formatRemaining } from "../src/timer.ts";
import type { Clock, Scheduler } from "../src/timer.ts";

/** 手動で進める時計と予約の仕組み。advance で時間を進めると、期限が来た予約を呼ぶ。 */
class FakeTime implements Clock, Scheduler {
  private current = 0;
  private nextId = 1;
  private readonly tasks = new Map<number, { at: number; callback: () => void }>();

  now(): number {
    return this.current;
  }

  schedule(delayMs: number, callback: () => void): unknown {
    const id = this.nextId++;
    this.tasks.set(id, { at: this.current + delayMs, callback });
    return id;
  }

  cancel(handle: unknown): void {
    this.tasks.delete(handle as number);
  }

  /** 予約が残っている数。取り消しの確認に使う。 */
  pendingCount(): number {
    return this.tasks.size;
  }

  /** 時間を ms 進め、その間に期限が来た予約を時刻順に呼ぶ。 */
  advance(ms: number): void {
    const target = this.current + ms;
    for (;;) {
      let dueId: number | null = null;
      let dueAt = Infinity;
      for (const [id, task] of this.tasks) {
        if (task.at <= target && task.at < dueAt) {
          dueId = id;
          dueAt = task.at;
        }
      }
      if (dueId === null) break;
      const task = this.tasks.get(dueId)!;
      this.tasks.delete(dueId);
      this.current = task.at;
      task.callback();
    }
    this.current = target;
  }
}

/** テスト用のタイマーと、終了通知の回数を数える仕組みを作る。 */
function setup() {
  const time = new FakeTime();
  let finishCount = 0;
  const timer = new CountdownTimer({
    clock: time,
    scheduler: time,
    onFinish: () => {
      finishCount += 1;
    },
  });
  return { time, timer, finished: () => finishCount };
}

const MINUTE = 60_000;

test("開始すると残り時間が減り、時間が来ると一度だけ終了通知が出る", () => {
  const { time, timer, finished } = setup();
  assert.equal(timer.start(3 * MINUTE), true);
  time.advance(MINUTE);
  assert.equal(timer.getRemainingMs(), 2 * MINUTE);
  time.advance(2 * MINUTE);
  assert.equal(timer.getStatus(), "finished");
  assert.equal(timer.getRemainingMs(), 0);
  assert.equal(finished(), 1);
  time.advance(10 * MINUTE);
  assert.equal(finished(), 1);
});

test("一時停止中は残り時間が減らず、終了通知も出ない", () => {
  const { time, timer, finished } = setup();
  timer.start(3 * MINUTE);
  time.advance(MINUTE);
  assert.equal(timer.pause(), true);
  assert.equal(timer.getStatus(), "paused");
  time.advance(10 * MINUTE);
  assert.equal(timer.getRemainingMs(), 2 * MINUTE);
  assert.equal(finished(), 0);
  assert.equal(time.pendingCount(), 0);
});

test("再開すると停止した時点の残り時間から続き、残りの分だけで終わる", () => {
  const { time, timer, finished } = setup();
  timer.start(3 * MINUTE);
  time.advance(MINUTE);
  timer.pause();
  time.advance(5 * MINUTE);
  assert.equal(timer.resume(), true);
  assert.equal(timer.getStatus(), "running");
  assert.equal(timer.getRemainingMs(), 2 * MINUTE);
  time.advance(30_000);
  assert.equal(timer.getRemainingMs(), 90_000);
  time.advance(90_000 - 1);
  assert.equal(finished(), 0);
  time.advance(1);
  assert.equal(finished(), 1);
});

test("一時停止と再開を繰り返しても残り時間が飛ばない", () => {
  const { time, timer } = setup();
  timer.start(MINUTE);
  for (let i = 0; i < 3; i++) {
    time.advance(10_000);
    timer.pause();
    time.advance(99_000);
    timer.resume();
  }
  assert.equal(timer.getRemainingMs(), 30_000);
});

test("計測中にリセットすると開始前の時間に戻り、終了通知が出ない", () => {
  const { time, timer, finished } = setup();
  timer.start(3 * MINUTE);
  time.advance(MINUTE);
  assert.equal(timer.reset(), true);
  assert.equal(timer.getStatus(), "idle");
  assert.equal(timer.getRemainingMs(), 3 * MINUTE);
  assert.equal(time.pendingCount(), 0);
  time.advance(10 * MINUTE);
  assert.equal(finished(), 0);
  assert.equal(timer.getRemainingMs(), 3 * MINUTE);
});

test("一時停止中にリセットしても開始前の時間に戻り、終了通知が出ない", () => {
  const { time, timer, finished } = setup();
  timer.start(3 * MINUTE);
  time.advance(MINUTE);
  timer.pause();
  assert.equal(timer.reset(), true);
  assert.equal(timer.getRemainingMs(), 3 * MINUTE);
  assert.equal(timer.resume(), false);
  time.advance(10 * MINUTE);
  assert.equal(finished(), 0);
});

test("終了後にリセットすると元の設定時間で待機する", () => {
  const { time, timer } = setup();
  timer.start(MINUTE);
  time.advance(MINUTE);
  assert.equal(timer.getStatus(), "finished");
  assert.equal(timer.reset(), true);
  assert.equal(timer.getStatus(), "idle");
  assert.equal(timer.getRemainingMs(), MINUTE);
});

test("取り消しが間に合わず古い予約が呼ばれても、終了通知は出ない", () => {
  // cancel が効かない予約の仕組みを使い、古い予約が後から呼ばれる場合を再現する。
  const time = new FakeTime();
  const leaky: Scheduler = {
    schedule: (delayMs, callback) => time.schedule(delayMs, callback),
    cancel: () => {},
  };
  let finishCount = 0;
  const timer = new CountdownTimer({
    clock: time,
    scheduler: leaky,
    onFinish: () => {
      finishCount += 1;
    },
  });
  timer.start(MINUTE);
  time.advance(10_000);
  timer.reset();
  time.advance(10 * MINUTE);
  assert.equal(finishCount, 0);

  // リセット後に開始し直した計測は、古い予約に関係なく正しい時刻に一度だけ終わる。
  timer.start(MINUTE);
  time.advance(MINUTE - 1);
  assert.equal(finishCount, 0);
  time.advance(1);
  assert.equal(finishCount, 1);
});

test("予約が早く呼ばれた場合は終了せず、残りの分を待つ", () => {
  const time = new FakeTime();
  // 1 秒より長い予約を 1 秒早く呼ぶ仕組み。
  // 1 秒以下の予約まで早めると、遅延 0 の予約し直しが同じ時刻で繰り返され、テストが終わらなくなる。
  const early: Scheduler = {
    schedule: (delayMs, callback) =>
      time.schedule(delayMs > 1000 ? delayMs - 1000 : delayMs, callback),
    cancel: (handle) => time.cancel(handle),
  };
  let finishCount = 0;
  const timer = new CountdownTimer({
    clock: time,
    scheduler: early,
    onFinish: () => {
      finishCount += 1;
    },
  });
  timer.start(5000);
  time.advance(4000);
  assert.equal(finishCount, 0);
  assert.equal(timer.getStatus(), "running");
  time.advance(1000);
  assert.equal(finishCount, 1);
});

test("計測中・一時停止中は別の計測を始めない", () => {
  const { time, timer } = setup();
  timer.start(3 * MINUTE);
  assert.equal(timer.start(MINUTE), false);
  time.advance(MINUTE);
  timer.pause();
  assert.equal(timer.start(MINUTE), false);
  assert.equal(timer.getRemainingMs(), 2 * MINUTE);
});

test("0 秒や無効な値では開始しない", () => {
  const { timer } = setup();
  assert.equal(timer.start(0), false);
  assert.equal(timer.start(-1000), false);
  assert.equal(timer.start(Number.NaN), false);
  assert.equal(timer.getStatus(), "idle");
});

test("状態に合わない操作は何もしない", () => {
  const { timer } = setup();
  assert.equal(timer.pause(), false);
  assert.equal(timer.resume(), false);
  assert.equal(timer.reset(), false);
  timer.start(MINUTE);
  assert.equal(timer.resume(), false);
});

test("残り時間を分:秒で表示する(端数の秒は切り上げ)", () => {
  assert.equal(formatRemaining(150_000), "2:30");
  assert.equal(formatRemaining(10 * MINUTE), "10:00");
  assert.equal(formatRemaining(59_001), "1:00");
  assert.equal(formatRemaining(1), "0:01");
  assert.equal(formatRemaining(0), "0:00");
  assert.equal(formatRemaining(-500), "0:00");
});
