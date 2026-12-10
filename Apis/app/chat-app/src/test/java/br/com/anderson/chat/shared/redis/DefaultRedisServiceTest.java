package br.com.anderson.chat.shared.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.List;
import java.util.Set;

@Testcontainers
class DefaultRedisServiceTest {

    private static final int REDIS_PORT = 6379;

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:alpine")).withExposedPorts(REDIS_PORT);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate template;

    private DefaultRedisService service;

    @BeforeAll
    static void connect() {
        connectionFactory = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT)));
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        template = new StringRedisTemplate(connectionFactory);
    }

    @AfterAll
    static void disconnect() {
        connectionFactory.destroy();
    }

    @BeforeEach
    void setUp() {
        template.execute((RedisCallback<Void>) (RedisConnection connection) -> {
            connection.serverCommands().flushAll();
            return null;
        });
        service = new DefaultRedisService(template);
    }

    @Nested
    class Values {

        @Test
        void getAndDeleteReturnsTheValueOnlyOnce() {
            service.set("value:once", "challenge", Duration.ofMinutes(1));

            assertThat(service.getAndDelete("value:once")).contains("challenge");
            assertThat(service.getAndDelete("value:once")).isEmpty();
            assertThat(service.exists("value:once")).isFalse();
        }

        @Test
        void setsAndGetsAValueWithTtl() {
            service.set("value:key", "hello", Duration.ofMinutes(5));

            assertThat(service.get("value:key")).contains("hello");
            assertThat(service.ttl("value:key")).hasValueSatisfying(ttl ->
                    assertThat(ttl).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(5)));
        }

        @Test
        void missingKeyReturnsEmpty() {
            assertThat(service.get("value:missing")).isEmpty();
        }

        @Test
        void setOverwritesTheValue() {
            service.set("value:key", "first", Duration.ofMinutes(1));
            service.set("value:key", "second", Duration.ofMinutes(1));

            assertThat(service.get("value:key")).contains("second");
        }

        @Test
        void setIfAbsentOnlyStoresTheFirstValue() {
            assertThat(service.setIfAbsent("value:nx", "first", Duration.ofMinutes(1))).isTrue();
            assertThat(service.setIfAbsent("value:nx", "second", Duration.ofMinutes(1))).isFalse();

            assertThat(service.get("value:nx")).contains("first");
            assertThat(service.ttl("value:nx")).isPresent();
        }

        @Test
        void valueExpiresAfterItsTtl() throws InterruptedException {
            service.set("value:short", "bye", Duration.ofMillis(200));

            Thread.sleep(400);

            assertThat(service.get("value:short")).isEmpty();
            assertThat(service.exists("value:short")).isFalse();
        }
    }

    @Nested
    class Keys {

        @Test
        void existsReflectsThePresenceOfTheKey() {
            assertThat(service.exists("key:a")).isFalse();

            service.set("key:a", "1", Duration.ofMinutes(1));

            assertThat(service.exists("key:a")).isTrue();
        }

        @Test
        void deleteReturnsWhetherTheKeyExisted() {
            service.set("key:a", "1", Duration.ofMinutes(1));

            assertThat(service.delete("key:a")).isTrue();
            assertThat(service.delete("key:a")).isFalse();
        }

        @Test
        void deleteManyReturnsHowManyExisted() {
            service.set("key:a", "1", Duration.ofMinutes(1));
            service.set("key:b", "2", Duration.ofMinutes(1));

            assertThat(service.delete(List.of("key:a", "key:b", "key:c"))).isEqualTo(2);
            assertThat(service.exists("key:a")).isFalse();
            assertThat(service.exists("key:b")).isFalse();
        }

        @Test
        void deleteManyWithAnEmptyCollectionDoesNothing() {
            assertThat(service.delete(List.of())).isZero();
        }

        @Test
        void expireChangesTheTtlOfAnExistingKey() {
            service.set("key:a", "1", Duration.ofMinutes(1));

            assertThat(service.expire("key:a", Duration.ofHours(1))).isTrue();
            assertThat(service.ttl("key:a")).hasValueSatisfying(ttl -> assertThat(ttl).isGreaterThan(Duration.ofMinutes(59)));
        }

        @Test
        void expireOnAMissingKeyReturnsFalse() {
            assertThat(service.expire("key:missing", Duration.ofMinutes(1))).isFalse();
        }

        @Test
        void ttlIsEmptyForMissingKeysAndKeysWithoutExpiration() {
            template.opsForValue().set("key:forever", "1");

            assertThat(service.ttl("key:missing")).isEmpty();
            assertThat(service.ttl("key:forever")).isEmpty();
        }
    }

    @Nested
    class Counters {

        @Test
        void incrementStartsAtOneAndGrows() {
            assertThat(service.increment("counter:a")).isEqualTo(1);
            assertThat(service.increment("counter:a")).isEqualTo(2);
            assertThat(service.increment("counter:a")).isEqualTo(3);
        }

        @Test
        void incrementWithinWindowSetsTheTtlOnTheFirstHit() {
            assertThat(service.incrementWithinWindow("rate:a", Duration.ofMinutes(15))).isEqualTo(1);

            assertThat(service.ttl("rate:a")).hasValueSatisfying(ttl ->
                    assertThat(ttl).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(15)));
        }

        @Test
        void incrementWithinWindowDoesNotExtendTheWindow() throws InterruptedException {
            service.incrementWithinWindow("rate:a", Duration.ofSeconds(10));
            Duration afterFirst = service.ttl("rate:a").orElseThrow();

            Thread.sleep(50);
            assertThat(service.incrementWithinWindow("rate:a", Duration.ofSeconds(10))).isEqualTo(2);
            Duration afterSecond = service.ttl("rate:a").orElseThrow();

            assertThat(afterSecond).isLessThan(afterFirst);
        }

        @Test
        void incrementWithinWindowRestartsAfterTheWindowExpires() throws InterruptedException {
            service.incrementWithinWindow("rate:a", Duration.ofMillis(200));
            service.incrementWithinWindow("rate:a", Duration.ofMillis(200));

            Thread.sleep(400);

            assertThat(service.incrementWithinWindow("rate:a", Duration.ofMillis(200))).isEqualTo(1);
        }
    }

    @Nested
    class Sets {

        @Test
        void addsAndReadsMembers() {
            assertThat(service.addToSet("set:a", "x", "y", "z")).isEqualTo(3);
            assertThat(service.addToSet("set:a", "x", "w")).isEqualTo(1);

            assertThat(service.members("set:a")).containsExactlyInAnyOrder("x", "y", "z", "w");
        }

        @Test
        void membersOfAMissingSetIsEmpty() {
            assertThat(service.members("set:missing")).isEmpty();
        }

        @Test
        void membersReturnsAnImmutableCopy() {
            service.addToSet("set:a", "x");

            Set<String> members = service.members("set:a");

            assertThatThrownBy(() -> members.add("y")).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void isMemberChecksASingleValue() {
            service.addToSet("set:a", "x");

            assertThat(service.isMember("set:a", "x")).isTrue();
            assertThat(service.isMember("set:a", "y")).isFalse();
            assertThat(service.isMember("set:missing", "x")).isFalse();
        }

        @Test
        void removesOnlyExistingMembers() {
            service.addToSet("set:a", "x", "y");

            assertThat(service.removeFromSet("set:a", "x", "nope")).isEqualTo(1);
            assertThat(service.members("set:a")).containsExactly("y");
        }

        @Test
        void replaceSetSwapsTheMembersAndSetsTheTtl() {
            service.addToSet("set:a", "old1", "old2");

            service.replaceSet("set:a", List.of("new1", "new2"), Duration.ofMinutes(30));

            assertThat(service.members("set:a")).containsExactlyInAnyOrder("new1", "new2");
            assertThat(service.ttl("set:a")).hasValueSatisfying(ttl ->
                    assertThat(ttl).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(30)));
        }

        @Test
        void replaceSetCreatesTheKeyWhenMissing() {
            service.replaceSet("set:new", List.of("a"), Duration.ofMinutes(1));

            assertThat(service.members("set:new")).containsExactly("a");
            assertThat(service.ttl("set:new")).isPresent();
        }

        @Test
        void replaceSetWithNoValuesDeletesTheKey() {
            service.addToSet("set:a", "x");

            service.replaceSet("set:a", List.of(), Duration.ofMinutes(1));

            assertThat(service.exists("set:a")).isFalse();
        }
    }

    @Nested
    class Locks {

        @Test
        void onlyOneOwnerAcquiresTheLock() {
            assertThat(service.tryLock("lock:job", "owner-a", Duration.ofMinutes(1))).isTrue();
            assertThat(service.tryLock("lock:job", "owner-b", Duration.ofMinutes(1))).isFalse();

            assertThat(service.get("lock:job")).contains("owner-a");
            assertThat(service.ttl("lock:job")).isPresent();
        }

        @Test
        void anotherOwnerCannotUnlock() {
            service.tryLock("lock:job", "owner-a", Duration.ofMinutes(1));

            assertThat(service.unlock("lock:job", "owner-b")).isFalse();
            assertThat(service.get("lock:job")).contains("owner-a");
        }

        @Test
        void theOwnerUnlocksAndTheLockCanBeAcquiredAgain() {
            service.tryLock("lock:job", "owner-a", Duration.ofMinutes(1));

            assertThat(service.unlock("lock:job", "owner-a")).isTrue();
            assertThat(service.exists("lock:job")).isFalse();
            assertThat(service.tryLock("lock:job", "owner-b", Duration.ofMinutes(1))).isTrue();
        }

        @Test
        void unlockingAMissingLockReturnsFalse() {
            assertThat(service.unlock("lock:missing", "owner-a")).isFalse();
        }

        @Test
        void expiredLockCanBeTakenByAnotherOwnerAndTheOldOwnerCannotReleaseIt() throws InterruptedException {
            service.tryLock("lock:job", "owner-a", Duration.ofMillis(200));
            Thread.sleep(400);

            assertThat(service.tryLock("lock:job", "owner-b", Duration.ofMinutes(1))).isTrue();
            assertThat(service.unlock("lock:job", "owner-a")).isFalse();
            assertThat(service.get("lock:job")).contains("owner-b");
        }
    }

    @Nested
    class Validation {

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        void blankKeyIsRejected(String key) {
            assertThatThrownBy(() -> service.get(key)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.set(key, "v", Duration.ofMinutes(1))).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.delete(List.of(key))).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void nullKeyIsRejected() {
            assertThatThrownBy(() -> service.get(null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        void ttlMustBePositive() {
            assertThatThrownBy(() -> service.set("k", "v", Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.set("k", "v", Duration.ofSeconds(-1))).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.incrementWithinWindow("k", Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.set("k", "v", null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        void setOperationsNeedAtLeastOneNonNullValue() {
            assertThatThrownBy(() -> service.addToSet("set:a")).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.removeFromSet("set:a")).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.addToSet("set:a", "x", null)).isInstanceOf(NullPointerException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "  "})
        void lockOwnerMustNotBeBlank(String owner) {
            assertThatThrownBy(() -> service.tryLock("lock:job", owner, Duration.ofMinutes(1)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.unlock("lock:job", owner))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void invalidArgumentsNeverReachRedis() {
            assertThatThrownBy(() -> service.set("value:never", "v", Duration.ZERO));

            assertThat(service.exists("value:never")).isFalse();
        }
    }
}