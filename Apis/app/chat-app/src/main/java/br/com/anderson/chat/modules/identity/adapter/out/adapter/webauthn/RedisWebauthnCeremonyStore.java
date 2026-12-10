package br.com.anderson.chat.modules.identity.adapter.out.adapter.webauthn;

import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony.SignUpProfile;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyTypeEnum;
import br.com.anderson.chat.shared.redis.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisWebauthnCeremonyStore implements WebauthnCeremonyStore {

    static final String KEY_PREFIX = "webauthn:ceremony:";
    static final String FORMAT_VERSION = "v2";
    static final String SEPARATOR = "|";
    static final String NONE = "-";
    static final int FIELDS = 9;

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final RedisService redisService;

    @Override
    public void save(WebauthnCeremony ceremony, Duration ttl) {
        boolean stored = redisService.setIfAbsent(key(ceremony.id()), serialize(ceremony), ttl);
        if (!stored) {
            throw new IllegalStateException("Webauthn ceremony " + ceremony.id() + " already exists");
        }
    }

    @Override
    public Optional<WebauthnCeremony> consume(UUID ceremonyId) {
        return redisService.getAndDelete(key(ceremonyId))
                .flatMap(value -> deserialize(ceremonyId, value));
    }

    private static String serialize(WebauthnCeremony ceremony) {
        SignUpProfile profile = ceremony.signUp();
        return String.join(SEPARATOR,
                FORMAT_VERSION,
                ceremony.type().name(),
                ENCODER.encodeToString(ceremony.challenge()),
                uuidOrNone(ceremony.userId()),
                uuidOrNone(ceremony.deviceId()),
                textOrNone(profile == null ? null : profile.phone()),
                textOrNone(profile == null ? null : profile.email()),
                textOrNone(profile == null ? null : profile.displayName()),
                profile == null ? NONE : ENCODER.encodeToString(profile.userHandle()));
    }

    private static Optional<WebauthnCeremony> deserialize(UUID ceremonyId, String value) {
        String[] parts = value.split("\\" + SEPARATOR, -1);
        if (parts.length != FIELDS || !FORMAT_VERSION.equals(parts[0])) {
            log.warn("Discarding webauthn ceremony {} with unknown format", ceremonyId);
            return Optional.empty();
        }
        try {
            String displayName = textOrNull(parts[7]);
            SignUpProfile profile = displayName == null
                    ? null
                    : new SignUpProfile(textOrNull(parts[5]), textOrNull(parts[6]), displayName, DECODER.decode(parts[8]));
            return Optional.of(new WebauthnCeremony(
                    ceremonyId,
                    WebauthnCeremonyTypeEnum.valueOf(parts[1]),
                    DECODER.decode(parts[2]),
                    uuidOrNull(parts[3]),
                    uuidOrNull(parts[4]),
                    profile));
        } catch (IllegalArgumentException ex) {
            log.warn("Discarding corrupted webauthn ceremony {}: {}", ceremonyId, ex.getMessage());
            return Optional.empty();
        }
    }

    private static String uuidOrNone(@Nullable UUID value) {
        return value == null ? NONE : value.toString();
    }

    private static @Nullable UUID uuidOrNull(String value) {
        return NONE.equals(value) ? null : UUID.fromString(value);
    }

    private static String textOrNone(@Nullable String value) {
        return value == null ? NONE : ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static @Nullable String textOrNull(String value) {
        return NONE.equals(value) ? null : new String(DECODER.decode(value), StandardCharsets.UTF_8);
    }

    private static String key(UUID ceremonyId) {
        return KEY_PREFIX + ceremonyId;
    }
}