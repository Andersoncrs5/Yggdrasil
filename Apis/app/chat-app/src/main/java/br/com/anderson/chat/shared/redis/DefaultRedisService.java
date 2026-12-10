package br.com.anderson.chat.shared.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class DefaultRedisService implements RedisService {

    private static final long KEY_MISSING = -2L;
    private static final long KEY_WITHOUT_TTL = -1L;

    private static final RedisScript<Long> INCREMENT_WITHIN_WINDOW = new DefaultRedisScript<>("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """, Long.class);

    private static final RedisScript<Long> UNLOCK_IF_OWNER = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;


    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redis.opsForValue().get(requireKey(key)));
    }

    @Override
    public Optional<String> getAndDelete(String key) {
        return Optional.ofNullable(redis.opsForValue().getAndDelete(requireKey(key)));
    }

    @Override
    public void set(String key, String value, Duration ttl) {
        redis.opsForValue().set(requireKey(key), Objects.requireNonNull(value, "value"), requireTtl(ttl));
    }

    @Override
    public boolean setIfAbsent(String key, String value, Duration ttl) {
        Boolean stored = redis.opsForValue().setIfAbsent(requireKey(key), Objects.requireNonNull(value, "value"), requireTtl(ttl));
        return Boolean.TRUE.equals(stored);
    }

    @Override
    public boolean exists(String key) {
        return Boolean.TRUE.equals(redis.hasKey(requireKey(key)));
    }

    @Override
    public boolean delete(String key) {
        return Boolean.TRUE.equals(redis.delete(requireKey(key)));
    }

    @Override
    public long delete(Collection<String> keys) {
        Objects.requireNonNull(keys, "keys");
        if (keys.isEmpty()) {
            return 0;
        }
        keys.forEach(DefaultRedisService::requireKey);
        Long deleted = redis.delete(keys);
        return deleted == null ? 0 : deleted;
    }

    @Override
    public boolean expire(String key, Duration ttl) {
        return Boolean.TRUE.equals(redis.expire(requireKey(key), requireTtl(ttl)));
    }

    @Override
    public Optional<Duration> ttl(String key) {
        Long millis = redis.getExpire(requireKey(key), TimeUnit.MILLISECONDS);
        if (millis == null || millis == KEY_MISSING || millis == KEY_WITHOUT_TTL) {
            return Optional.empty();
        }
        return Optional.of(Duration.ofMillis(millis));
    }

    @Override
    public long increment(String key) {
        Long value = redis.opsForValue().increment(requireKey(key));
        return Objects.requireNonNull(value, "INCR returned null");
    }

    @Override
    public long incrementWithinWindow(String key, Duration window) {
        Long value = redis.execute(INCREMENT_WITHIN_WINDOW, List.of(requireKey(key)),
                String.valueOf(requireTtl(window).toMillis()));
        return Objects.requireNonNull(value, "increment script returned null");
    }

    @Override
    public Set<String> members(String key) {
        Set<String> members = redis.opsForSet().members(requireKey(key));
        return members == null ? Set.of() : Set.copyOf(members);
    }

    @Override
    public boolean isMember(String key, String value) {
        return Boolean.TRUE.equals(redis.opsForSet().isMember(requireKey(key), Objects.requireNonNull(value, "value")));
    }

    @Override
    public long addToSet(String key, String... values) {
        requireValues(values);
        Long added = redis.opsForSet().add(requireKey(key), values);
        return added == null ? 0 : added;
    }

    @Override
    public long removeFromSet(String key, String... values) {
        requireValues(values);
        Long removed = redis.opsForSet().remove(requireKey(key), (Object[]) values);
        return removed == null ? 0 : removed;
    }

    @Override
    public void replaceSet(String key, Collection<String> values, Duration ttl) {
        String validKey = requireKey(key);
        Duration validTtl = requireTtl(ttl);
        String[] members = Objects.requireNonNull(values, "values").toArray(String[]::new);
        if (members.length == 0) {
            redis.delete(validKey);
            return;
        }
        requireValues(members);

        redis.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public <K, V> List<Object> execute(RedisOperations<K, V> operations) {
                RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                ops.multi();
                ops.delete(validKey);
                ops.opsForSet().add(validKey, members);
                ops.expire(validKey, validTtl);
                return ops.exec();
            }
        });
    }

    @Override
    public boolean tryLock(String key, String owner, Duration ttl) {
        return setIfAbsent(key, requireOwner(owner), ttl);
    }

    @Override
    public boolean unlock(String key, String owner) {
        Long released = redis.execute(UNLOCK_IF_OWNER, List.of(requireKey(key)), requireOwner(owner));
        return released != null && released > 0;
    }

    private static String requireKey(String key) {
        Objects.requireNonNull(key, "key");
        if (key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        return key;
    }

    private static Duration requireTtl(Duration ttl) {
        Objects.requireNonNull(ttl, "ttl");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        return ttl;
    }

    private static String requireOwner(String owner) {
        Objects.requireNonNull(owner, "owner");
        if (owner.isBlank()) {
            throw new IllegalArgumentException("owner must not be blank");
        }
        return owner;
    }

    private static void requireValues(String[] values) {
        Objects.requireNonNull(values, "values");
        if (values.length == 0) {
            throw new IllegalArgumentException("at least one value is required");
        }
        for (String value : values) {
            Objects.requireNonNull(value, "value");
        }
    }
}