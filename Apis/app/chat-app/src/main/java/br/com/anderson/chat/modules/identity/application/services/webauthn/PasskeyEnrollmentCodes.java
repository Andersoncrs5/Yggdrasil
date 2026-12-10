package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.PasskeyEnrollmentStore;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PasskeyEnrollmentCodes {

    public static final Duration TTL = Duration.ofMinutes(30);
    static final String SEPARATOR = ".";

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final ChallengeGenerator randomBytes;
    private final TokenHasher hasher;
    private final PasskeyEnrollmentStore store;

    public @NonNull String issue(@NonNull UUID userId) {
        Objects.requireNonNull(userId, "userId");
        String secret = ENCODER.encodeToString(randomBytes.generate());
        store.save(userId, hasher.hash(secret), TTL);
        return userId + SEPARATOR + secret;
    }

    public @NonNull Optional<UUID> redeem(@NonNull String code) {
        Objects.requireNonNull(code, "code");
        int separator = code.indexOf(SEPARATOR);
        if (separator <= 0 || separator == code.length() - 1) {
            return Optional.empty();
        }

        UUID userId;
        try {
            userId = UUID.fromString(code.substring(0, separator));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
        String secret = code.substring(separator + 1);

        return store.consume(userId)
                .filter(storedHash -> MessageDigest.isEqual(storedHash, hasher.hash(secret)))
                .map(storedHash -> userId);
    }
}