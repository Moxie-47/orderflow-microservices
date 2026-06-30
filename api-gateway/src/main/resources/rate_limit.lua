-- Atomic fixed-window rate limiter.
-- KEYS[1] = rate limit key (e.g. "rl:orders:USER:<id>:<window>")
-- ARGV[1] = limit (max requests in window)
-- ARGV[2] = window seconds (TTL)
-- Returns: { allowed (1/0), currentCount }

local current = redis.call('INCR', KEYS[1])
if current == 1 then
    redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))
end
if current > tonumber(ARGV[1]) then
    return {0, current}
end
return {1, current}
