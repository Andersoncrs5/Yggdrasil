package br.com.anderson.chat.modules.identity.port.out.webauthn;

public interface ChallengeGenerator {
    byte[] generate();
}