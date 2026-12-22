-- Atomic Sliding-Window Rate Limiter
-- KEYS[1]: rate limit key (ZSET)
-- ARGV[1]: window size in milliseconds
-- ARGV[2]: max allowed requests in window
-- ARGV[3]: current epoch time in milliseconds
-- ARGV[4]: unique member id for this request
-- Returns: { allowed (1 or 0), remaining, retry_after_ms }

local key = KEYS[1]
local window_ms = tonumber(ARGV[1])
local limit = tonumber(ARGV[2])
local now_ms = tonumber(ARGV[3])
local member = ARGV[4]
local window_start = now_ms - window_ms

redis.call('ZREMRANGEBYSCORE', key, '-inf', window_start)
local current = redis.call('ZCARD', key)

if current >= limit then
  local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
  local retry_after_ms = window_ms
  if oldest[2] then
    retry_after_ms = math.max(1, (tonumber(oldest[2]) + window_ms) - now_ms)
  end
  redis.call('PEXPIRE', key, window_ms)
  return {0, 0, retry_after_ms}
end

redis.call('ZADD', key, now_ms, member)
redis.call('PEXPIRE', key, window_ms)
local remaining = math.max(0, limit - current - 1)
return {1, remaining, 0}
