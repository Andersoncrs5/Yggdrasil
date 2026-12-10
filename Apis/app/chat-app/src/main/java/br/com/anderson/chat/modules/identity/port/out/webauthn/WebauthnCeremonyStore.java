package br.com.anderson.chat.modules.identity.port.out.webauthn;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

public interface WebauthnCeremonyStore {

    void save(WebauthnCeremony ceremony, Duration ttl);

    Optional<WebauthnCeremony> consume(UUID ceremonyId);
}