package br.com.anderson.chat.modules.identity.adapter.out.adapter.security;

import br.com.anderson.chat.modules.identity.application.properties.AccessTokenProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JwtConfig {

    static final int MIN_SECRET_BYTES = 32;

    @Bean
    SecretKey accessTokenSecretKey(AccessTokenProperties properties) {
        byte[] bytes = Base64.getDecoder().decode(properties.secret());
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("access token secret must have at least " + MIN_SECRET_BYTES + " bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey accessTokenSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(accessTokenSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey accessTokenSecretKey) {
        return NimbusJwtDecoder.withSecretKey(accessTokenSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}