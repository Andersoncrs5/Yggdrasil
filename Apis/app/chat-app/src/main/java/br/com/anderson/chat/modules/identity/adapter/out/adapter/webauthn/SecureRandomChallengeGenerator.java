package br.com.anderson.chat.modules.identity.adapter.out.adapter.webauthn;

import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class SecureRandomChallengeGenerator implements ChallengeGenerator {

    private final SecureRandom random = new SecureRandom();

    @Override
    public byte[] generate() {
        byte[] challenge = new byte[WebauthnCeremony.CHALLENGE_BYTES];
        random.nextBytes(challenge);
        return challenge;
    }
}