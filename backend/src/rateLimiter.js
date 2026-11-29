export class RateLimiter {
  constructor({ windowMs, maxRequests, dailyQuota, nowFn = () => Date.now() }) {
    this.windowMs = windowMs;
    this.maxRequests = maxRequests;
    this.dailyQuota = dailyQuota;
    this.nowFn = nowFn;
    this.windows = new Map();
    this.dailyUsage = new Map();
  }

  consume(userKey) {
    const now = this.nowFn();
    const key = String(userKey || 'anonymous');

    // 1. Sliding-window burst rate limit
    const timestamps = (this.windows.get(key) || []).filter((ts) => now - ts < this.windowMs);
    if (timestamps.length >= this.maxRequests) {
      const oldest = timestamps[0];
      const retryAfterSeconds = Math.max(1, Math.ceil((this.windowMs - (now - oldest)) / 1000));
      this.windows.set(key, timestamps);
      return {
        allowed: false,
        reason: 'rate_limit',
        retryAfterSeconds,
        remainingWindow: 0,
        remainingDaily: this.getRemainingDaily(key, now),
        message: `Rate limit reached (${this.maxRequests} requests per ${Math.round(this.windowMs / 1000)}s). Please wait ${retryAfterSeconds}s.`,
      };
    }

    // 2. Daily per-user usage quota
    const dayBucket = new Date(now).toISOString().slice(0, 10);
    const existingDaily = this.dailyUsage.get(key);
    const currentDayCount = existingDaily && existingDaily.day === dayBucket ? existingDaily.count : 0;

    if (currentDayCount >= this.dailyQuota) {
      return {
        allowed: false,
        reason: 'daily_quota',
        retryAfterSeconds: 3600,
        remainingWindow: Math.max(0, this.maxRequests - timestamps.length),
        remainingDaily: 0,
        message: `Daily usage limit (${this.dailyQuota} requests/day) reached. Try again tomorrow.`,
      };
    }

    timestamps.push(now);
    this.windows.set(key, timestamps);
    this.dailyUsage.set(key, { day: dayBucket, count: currentDayCount + 1 });

    return {
      allowed: true,
      retryAfterSeconds: 0,
      remainingWindow: Math.max(0, this.maxRequests - timestamps.length),
      remainingDaily: Math.max(0, this.dailyQuota - (currentDayCount + 1)),
    };
  }

  getRemainingDaily(key, now) {
    const dayBucket = new Date(now).toISOString().slice(0, 10);
    const existing = this.dailyUsage.get(key);
    const used = existing && existing.day === dayBucket ? existing.count : 0;
    return Math.max(0, this.dailyQuota - used);
  }
}
