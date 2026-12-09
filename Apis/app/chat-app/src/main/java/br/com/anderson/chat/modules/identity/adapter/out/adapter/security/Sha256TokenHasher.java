package br.com.anderson.chat.modules.identity.adapter.out.adapter.security;

import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

@Component
public class Sha256TokenHasher implements TokenHasher {

    private static final String ALGORITHM = "SHA-256";

    @Override
    public byte[] hash(String rawToken) {
        Objects.requireNonNull(rawToken, "rawToken");
        try {
            return MessageDigest.getInstance(ALGORITHM).digest(rawToken.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ALGORITHM + " is not available", ex);
        }
    }
}