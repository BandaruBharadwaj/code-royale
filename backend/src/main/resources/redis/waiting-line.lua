-- The line of players who wait for a random opponent.
--
-- Redis runs this script from start to end without doing anything else in between. So two
-- requests at the same moment can never take the same player out of the line.
--
--   matchmaking:line:<difficulty>   waiting players, sorted by rating
--   matchmaking:player:<id>         difficulty, rating, since, seen (times in milliseconds)
--   matchmaking:before:<id>         the same after a match, for the way back into the line
--   matchmaking:pairing:<id>        a battle is being created for this player right now
--
-- ARGV: action, player id, current time and, to join, difficulty and rating

local AWAY_AFTER = 10000 -- without a sign of life, a player has closed the page
local FIRST_RANGE = 100
local WIDER_BY = 50
local WIDER_EVERY = 5000
local WIDEST_RANGE = 500

local action, id, now = ARGV[1], ARGV[2], tonumber(ARGV[3])

local function key(kind, name)
  return 'matchmaking:' .. kind .. ':' .. name
end

local function read(player)
  local values = redis.call('HMGET', key('player', player), 'difficulty', 'rating', 'since', 'seen')
  if not values[1] then
    return nil
  end
  return { difficulty = values[1], rating = tonumber(values[2]), since = values[3], seen = tonumber(values[4]) }
end

local function remove(player)
  local difficulty = redis.call('HGET', key('player', player), 'difficulty')
  if difficulty then
    redis.call('ZREM', key('line', difficulty), player)
    redis.call('DEL', key('player', player))
  end
end

local function range(since)
  local steps = math.floor(math.max(0, now - tonumber(since)) / WIDER_EVERY)
  return math.min(WIDEST_RANGE, FIRST_RANGE + WIDER_BY * steps)
end

-- Whoever waits longest is served first, and their range counts
local function find_opponent(me)
  local best
  local line = key('line', me.difficulty)
  for _, other in ipairs(redis.call('ZRANGEBYSCORE', line, me.rating - WIDEST_RANGE, me.rating + WIDEST_RANGE)) do
    if other ~= id then
      local them = read(other)
      if not them or now - them.seen > AWAY_AFTER then
        remove(other)
        redis.call('ZREM', line, other)
      else
        local reach = math.max(range(me.since), range(them.since))
        if math.abs(me.rating - them.rating) <= reach
            and (not best or tonumber(them.since) < tonumber(best.since)) then
          best = them
          best.id = other
        end
      end
    end
  end
  return best
end

local function take_out(player, difficulty)
  redis.call('ZREM', key('line', difficulty), player)
  redis.call('RENAME', key('player', player), key('before', player))
  redis.call('PEXPIRE', key('before', player), 60000)
  redis.call('SET', key('pairing', player), '1', 'PX', 5000)
end

if action == 'join' then
  local me = read(id)
  redis.call('DEL', key('before', id), key('pairing', id))
  if me and me.difficulty == ARGV[4] and now - me.seen <= AWAY_AFTER then
    redis.call('HSET', key('player', id), 'seen', ARGV[3])
  else
    remove(id)
    redis.call('HSET', key('player', id), 'difficulty', ARGV[4], 'rating', ARGV[5], 'since', ARGV[3], 'seen', ARGV[3])
    redis.call('ZADD', key('line', ARGV[4]), ARGV[5], id)
  end

elseif action == 'come-back' then
  redis.call('DEL', key('pairing', id))
  if redis.call('EXISTS', key('before', id)) == 1 then
    remove(id)
    redis.call('RENAME', key('before', id), key('player', id))
    redis.call('PERSIST', key('player', id))
    redis.call('HSET', key('player', id), 'seen', ARGV[3])
    local me = read(id)
    redis.call('ZADD', key('line', me.difficulty), me.rating, id)
  end

elseif action == 'paired' then
  redis.call('DEL', key('pairing', id))

elseif action == 'leave' then
  remove(id)
  redis.call('DEL', key('before', id), key('pairing', id))

elseif action == 'search' then
  local me = read(id)
  if not me then
    return { redis.call('EXISTS', key('pairing', id)) == 1 and 'PAIRING' or 'GONE' }
  end
  if now - me.seen > AWAY_AFTER then
    remove(id)
    return { 'GONE' }
  end
  redis.call('HSET', key('player', id), 'seen', ARGV[3])
  local opponent = find_opponent(me)
  if opponent then
    take_out(id, me.difficulty)
    take_out(opponent.id, me.difficulty)
    return { 'MATCHED', me.difficulty, opponent.id }
  end
  return { 'WAITING', me.difficulty, me.since, tostring(me.rating), tostring(range(me.since)) }
end

return {}
