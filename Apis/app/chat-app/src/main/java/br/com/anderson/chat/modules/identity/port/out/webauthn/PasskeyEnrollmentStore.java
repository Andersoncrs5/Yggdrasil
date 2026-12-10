package br.com.anderson.chat.modules.identity.port.out.webauthn;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

public interface PasskeyEnrollmentStore {

    void save(UUID userId, byte[] secretHash, Duration ttl);

    Optional<byte[]> consume(UUID userId);
}