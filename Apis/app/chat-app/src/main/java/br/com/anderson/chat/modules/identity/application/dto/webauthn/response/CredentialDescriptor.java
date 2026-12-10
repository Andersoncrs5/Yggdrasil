package br.com.anderson.chat.modules.identity.application.dto.webauthn.response;

import java.util.List;

public record CredentialDescriptor(String type, String id, List<String> transports) {

    public static final String PUBLIC_KEY = "public-key";
}