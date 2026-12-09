package br.com.anderson.chat.modules.identity.application.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

class RefreshTokenCodecTest {

    private final RefreshTokenCodec codec = new RefreshTokenCodec();

    @Test
    void tokenTem43CaracteresBase64Url() {
        String token = codec.generate();

        assertThat(token).hasSize(43).matches("^[A-Za-z0-9_-]+$");
        assertThat(codec.looksValid(token)).isTrue();
    }

    @Test
    void tokensSaoDiferentes() {
        var tokens = new HashSet<String>();
        for (int i = 0; i < 1000; i++) {
            tokens.add(codec.generate());
        }
        assertThat(tokens).hasSize(1000);
    }

    @Test
    void hashEDeterministicoECom32Bytes() {
        byte[] h1 = codec.hash("abc");
        byte[] h2 = codec.hash("abc");

        assertThat(h1).hasSize(32).isEqualTo(h2);
        // SHA-256("abc"), vetor de teste do NIST
        assertThat(HexFormat.of().formatHex(h1))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void descartaTokensMalFormados() {
        assertThat(codec.looksValid(null)).isFalse();
        assertThat(codec.looksValid("curto")).isFalse();
        assertThat(codec.looksValid("a".repeat(42) + "=")).isFalse();
        assertThat(codec.looksValid("a".repeat(42) + "+")).isFalse();
    }
}