// Quiq Timer の計測ロジック(画面や通知手段に依存しない部分)。
//
// 対応環境(Windows・スマホ・Web など)が未決定のため、時刻の取得と
// 終了通知の予約は外から差し替えられるようにしている。
// 画面表示・音・端末通知は、対応環境が決まってから別に実装する。

/** 現在時刻をミリ秒で返す時計。本番では Date.now など、テストでは偽の時計を渡す。 */
export interface Clock {
  now(): number;
}

/** 終了通知の予約を行う仕組み。予約は cancel で取り消せる必要がある。 */
export interface Scheduler {
  /** delayMs 後に callback を一度だけ呼ぶ予約をし、取り消し用の値を返す。 */
  schedule(delayMs: number, callback: () => void): unknown;
  /** schedule が返した値を受け取り、まだ呼ばれていない予約を取り消す。 */
  cancel(handle: unknown): void;
}

/**
 * タイマーの状態。
 * - idle: 開始前(またはリセット後)の待機
 * - running: 計測中
 * - paused: 一時停止中
 * - finished: 終了済み
 */
export type TimerStatus = "idle" | "running" | "paused" | "finished";

export interface TimerOptions {
  clock: Clock;
  scheduler: Scheduler;
  /** 計測が最後まで進んだときに一度だけ呼ばれる。画面表示・音などはここに繋ぐ。 */
  onFinish: () => void;
}

/** 一度に1つだけ動かす単発のカウントダウンタイマー。 */
export class CountdownTimer {
  private readonly clock: Clock;
  private readonly scheduler: Scheduler;
  private readonly onFinish: () => void;

  private status: TimerStatus = "idle";
  /** 開始時に設定した時間。リセットするとこの時間で待機に戻る。 */
  private durationMs = 0;
  /** 計測中の終了予定時刻。計測中以外は使わない。 */
  private endAt = 0;
  /** 一時停止した時点の残り時間。一時停止中以外は使わない。 */
  private pausedRemainingMs = 0;
  /** 予約中の終了通知。予約がなければ null。 */
  private pendingHandle: unknown = null;
  /**
   * 予約の世代番号。予約を取り消すたびに進める。
   * 取り消しが間に合わず古い予約が呼ばれても、番号が違えば通知しない。
   */
  private generation = 0;

  constructor(options: TimerOptions) {
    this.clock = options.clock;
    this.scheduler = options.scheduler;
    this.onFinish = options.onFinish;
  }

  /** 現在の状態を返す。 */
  getStatus(): TimerStatus {
    return this.status;
  }

  /** 設定時間(リセット後に戻る時間)を返す。 */
  getDurationMs(): number {
    return this.durationMs;
  }

  /** 残り時間をミリ秒で返す。0 未満にはならない。 */
  getRemainingMs(): number {
    switch (this.status) {
      case "idle":
        return this.durationMs;
      case "running":
        return Math.max(0, this.endAt - this.clock.now());
      case "paused":
        return this.pausedRemainingMs;
      case "finished":
        return 0;
    }
  }

  /**
   * 指定した時間で計測を始める。
   * 計測中・一時停止中は別の計測を始めない(タイマーは1つだけ)。
   * 0 以下や数でない値では始めない。
   * @returns 始めた場合は true
   */
  start(durationMs: number): boolean {
    if (this.status === "running" || this.status === "paused") {
      return false;
    }
    if (!Number.isFinite(durationMs) || durationMs <= 0) {
      return false;
    }
    this.durationMs = durationMs;
    this.runFor(durationMs);
    return true;
  }

  /**
   * 計測を一時停止する。残り時間を記録し、終了通知の予約を取り消す。
   * @returns 一時停止した場合は true(計測中でなければ false)
   */
  pause(): boolean {
    if (this.status !== "running") {
      return false;
    }
    // 予約を取り消す前に残り時間を確定させる。
    this.pausedRemainingMs = Math.max(0, this.endAt - this.clock.now());
    this.cancelPending();
    this.status = "paused";
    return true;
  }

  /**
   * 一時停止した時点の残り時間から計測を続ける。
   * @returns 再開した場合は true(一時停止中でなければ false)
   */
  resume(): boolean {
    if (this.status !== "paused") {
      return false;
    }
    this.runFor(this.pausedRemainingMs);
    return true;
  }

  /**
   * 計測と未送信の終了通知を取り消し、設定時間で待機に戻す。
   * 開始前に呼んだ場合は何もしない。
   * @returns リセットした場合は true
   */
  reset(): boolean {
    if (this.status === "idle") {
      return false;
    }
    this.cancelPending();
    this.pausedRemainingMs = 0;
    this.status = "idle";
    return true;
  }

  /** remainingMs 後に終わる計測を始め、終了通知を予約する。 */
  private runFor(remainingMs: number): void {
    this.cancelPending();
    this.endAt = this.clock.now() + remainingMs;
    this.status = "running";
    const myGeneration = this.generation;
    this.pendingHandle = this.scheduler.schedule(remainingMs, () => {
      this.handleScheduled(myGeneration);
    });
  }

  /** 予約した時刻になったときの処理。取り消し済みの予約なら何もしない。 */
  private handleScheduled(scheduledGeneration: number): void {
    if (scheduledGeneration !== this.generation || this.status !== "running") {
      return;
    }
    this.pendingHandle = null;
    const remaining = this.endAt - this.clock.now();
    if (remaining > 0) {
      // 予約が早く呼ばれた場合は、残りの分だけ予約し直す。
      this.runFor(remaining);
      return;
    }
    this.status = "finished";
    this.onFinish();
  }

  /** 予約中の終了通知を取り消し、古い予約が呼ばれても無視されるようにする。 */
  private cancelPending(): void {
    if (this.pendingHandle !== null) {
      this.scheduler.cancel(this.pendingHandle);
      this.pendingHandle = null;
    }
    this.generation += 1;
  }
}

/**
 * 残り時間を「分:秒」の表示用文字列にする(例: 150000 → "2:30")。
 * 端数の秒は切り上げ、残りがある間は "0:00" と表示しないようにする。
 */
export function formatRemaining(remainingMs: number): string {
  const totalSeconds = Math.ceil(Math.max(0, remainingMs) / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, "0")}`;
}
