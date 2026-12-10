package br.com.anderson.chat.shared.redis;

import java.time.Duration;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface RedisService {

    Optional<String> get(String key);

    Optional<String> getAndDelete(String key);

    void set(String key, String value, Duration ttl);

    boolean setIfAbsent(String key, String value, Duration ttl);

    boolean exists(String key);

    boolean delete(String key);

    long delete(Collection<String> keys);

    boolean expire(String key, Duration ttl);

    Optional<Duration> ttl(String key);

    long increment(String key);

    long incrementWithinWindow(String key, Duration window);

    Set<String> members(String key);

    boolean isMember(String key, String value);

    long addToSet(String key, String... values);

    long removeFromSet(String key, String... values);

    void replaceSet(String key, Collection<String> values, Duration ttl);

    boolean tryLock(String key, String owner, Duration ttl);

    boolean unlock(String key, String owner);
}