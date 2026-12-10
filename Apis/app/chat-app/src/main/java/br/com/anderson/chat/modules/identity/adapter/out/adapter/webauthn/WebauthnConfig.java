package br.com.anderson.chat.modules.identity.adapter.out.adapter.webauthn;

import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Configuration
public class WebauthnConfig {

    @Bean
    WebAuthnManager webAuthnManager() {
        return WebAuthnManager.createNonStrictWebAuthnManager();
    }

    @Bean
    List<PublicKeyCredentialParameters> webauthnPublicKeyCredentialParameters() {
        return List.of(
                new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256),
                new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.EdDSA),
                new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.RS256));
    }

    @Bean
    Set<Origin> webauthnAllowedOrigins(WebauthnProperties properties) {
        return properties.allowedOrigins().stream()
                .map(Origin::new)
                .collect(Collectors.toUnmodifiableSet());
    }
}