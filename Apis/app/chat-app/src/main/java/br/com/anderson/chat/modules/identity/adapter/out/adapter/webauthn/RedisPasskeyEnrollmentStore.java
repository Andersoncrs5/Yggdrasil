package br.com.anderson.chat.modules.identity.adapter.out.adapter.webauthn;

import br.com.anderson.chat.modules.identity.port.out.webauthn.PasskeyEnrollmentStore;
import br.com.anderson.chat.shared.redis.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisPasskeyEnrollmentStore implements PasskeyEnrollmentStore {

    static final String KEY_PREFIX = "webauthn:enrollment:";

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final RedisService redisService;

    @Override
    public void save(UUID userId, byte[] secretHash, Duration ttl) {
        Objects.requireNonNull(secretHash, "secretHash");
        redisService.set(key(userId), ENCODER.encodeToString(secretHash), ttl);
    }

    @Override
    public Optional<byte[]> consume(UUID userId) {
        return redisService.getAndDelete(key(userId)).flatMap(value -> {
            try {
                return Optional.of(DECODER.decode(value));
            } catch (IllegalArgumentException ex) {
                log.warn("Discarding corrupted enrollment code for user {}", userId);
                return Optional.empty();
            }
        });
    }

    private static String key(UUID userId) {
        return KEY_PREFIX + Objects.requireNonNull(userId, "userId");
    }
}