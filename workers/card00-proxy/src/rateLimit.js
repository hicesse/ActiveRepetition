const MINUTE_MS = 60_000;

function utcDayKey(nowMs) {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function secondsUntilNextUtcDay(nowMs) {
  const nextDayStart = Date.UTC(
    new Date(nowMs).getUTCFullYear(),
    new Date(nowMs).getUTCMonth(),
    new Date(nowMs).getUTCDate() + 1
  );
  return Math.max(1, Math.ceil((nextDayStart - nowMs) / 1000));
}

/**
 * Lightweight per-UID in-memory sliding-minute + UTC-day rate limiter.
 * Zero external storage cost on Cloudflare Workers Free Tier.
 */
export function createRateLimiter({
  perMinute = 6,
  perDay = 40,
  maxBuckets = 2000,
  nowMsFn = () => Date.now(),
} = {}) {
  const buckets = new Map();

  function pruneIfNeeded(nowMs, currentDay) {
    if (buckets.size < maxBuckets) return;
    for (const [uid, bucket] of buckets.entries()) {
      const recent = bucket.minuteHits.filter((ts) => nowMs - ts < MINUTE_MS);
      if (recent.length === 0 && bucket.dayKey !== currentDay) {
        buckets.delete(uid);
      }
    }
    if (buckets.size >= maxBuckets) {
      const oldestKey = buckets.keys().next().value;
      if (oldestKey !== undefined) buckets.delete(oldestKey);
    }
  }

  function consume(uid, limits = {}) {
    const minuteLimit = Math.max(1, limits.perMinute ?? perMinute);
    const dayLimit = Math.max(1, limits.perDay ?? perDay);
    const nowMs = nowMsFn();
    const currentDay = utcDayKey(nowMs);

    pruneIfNeeded(nowMs, currentDay);

    let bucket = buckets.get(uid);
    if (!bucket) {
      bucket = { minuteHits: [], dayKey: currentDay, dayCount: 0 };
      buckets.set(uid, bucket);
    }

    if (bucket.dayKey !== currentDay) {
      bucket.dayKey = currentDay;
      bucket.dayCount = 0;
    }

    bucket.minuteHits = bucket.minuteHits.filter((ts) => nowMs - ts < MINUTE_MS);

    if (bucket.dayCount >= dayLimit) {
      return {
        allowed: false,
        reason: "daily_limit",
        retryAfterSeconds: secondsUntilNextUtcDay(nowMs),
        remainingMinute: Math.max(0, minuteLimit - bucket.minuteHits.length),
        remainingDay: 0,
      };
    }

    if (bucket.minuteHits.length >= minuteLimit) {
      const oldestHit = bucket.minuteHits[0];
      const retryAfterSeconds = Math.max(1, Math.ceil((MINUTE_MS - (nowMs - oldestHit)) / 1000));
      return {
        allowed: false,
        reason: "minute_limit",
        retryAfterSeconds,
        remainingMinute: 0,
        remainingDay: Math.max(0, dayLimit - bucket.dayCount),
      };
    }

    bucket.minuteHits.push(nowMs);
    bucket.dayCount += 1;

    return {
      allowed: true,
      reason: null,
      retryAfterSeconds: 0,
      remainingMinute: Math.max(0, minuteLimit - bucket.minuteHits.length),
      remainingDay: Math.max(0, dayLimit - bucket.dayCount),
    };
  }

  return { consume };
}
