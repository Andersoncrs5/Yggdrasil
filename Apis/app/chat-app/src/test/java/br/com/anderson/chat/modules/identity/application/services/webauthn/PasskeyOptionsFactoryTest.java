package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DISPLAY_NAME;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.CredentialDescriptor;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO.AuthenticatorSelection;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO.CredentialParameter;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialRequestOptionsDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;
import java.util.Map;

class PasskeyOptionsFactoryTest {

    private static final Base64.Encoder URL = Base64.getUrlEncoder().withoutPadding();

    private final PasskeyOptionsFactory factory = new PasskeyOptionsFactory(WebauthnTestData.properties());

    private static String encoded(byte[] value) {
        return URL.encodeToString(value);
    }

    @Nested
    class Creation {

        @Test
        void describesTheRelyingPartyAndTheUser() {
            PublicKeyCredentialCreationOptionsDTO options = factory.creation(
                    WebauthnTestData.challenge(), WebauthnTestData.userHandle(), EMAIL, DISPLAY_NAME, List.of());

            assertThat(options.rp().id()).isEqualTo("localhost");
            assertThat(options.rp().name()).isEqualTo("Yggdrasil");
            assertThat(options.user().id()).isEqualTo(encoded(WebauthnTestData.userHandle()));
            assertThat(options.user().name()).isEqualTo(EMAIL);
            assertThat(options.user().displayName()).isEqualTo(DISPLAY_NAME);
            assertThat(options.challenge()).isEqualTo(encoded(WebauthnTestData.challenge()));
            assertThat(options.challenge()).doesNotContain("=", "+", "/");
        }

        @Test
        void offersEs256EdDsaAndRs256InPreferenceOrder() {
            PublicKeyCredentialCreationOptionsDTO options = factory.creation(
                    WebauthnTestData.challenge(), WebauthnTestData.userHandle(), EMAIL, DISPLAY_NAME, List.of());

            assertThat(options.pubKeyCredParams()).containsExactly(
                    new CredentialParameter("public-key", -7L),
                    new CredentialParameter("public-key", -8L),
                    new CredentialParameter("public-key", -257L));
        }

        @Test
        void usesTheConfiguredTimeoutAndPolicies() {
            PublicKeyCredentialCreationOptionsDTO options = factory.creation(
                    WebauthnTestData.challenge(), WebauthnTestData.userHandle(), EMAIL, DISPLAY_NAME, List.of());

            assertThat(options.timeout()).isEqualTo(60_000L);
            assertThat(options.authenticatorSelection())
                    .isEqualTo(new AuthenticatorSelection("preferred", false, "preferred", null));
            assertThat(options.attestation()).isEqualTo("none");
            assertThat(options.extensions()).isEqualTo(Map.of("credProps", true));
            assertThat(options.excludeCredentials()).isEmpty();
        }

        @Test
        void excludesTheExistingCredentialsWithSortedTransports() {
            WebauthnCredentialEntity first = WebauthnTestData.passkey();
            WebauthnCredentialEntity second = WebauthnTestData.passkey(OTHER_PASSKEY_ID, USER_ID);

            PublicKeyCredentialCreationOptionsDTO options = factory.creation(
                    WebauthnTestData.challenge(), WebauthnTestData.userHandle(), EMAIL, DISPLAY_NAME,
                    List.of(first, second));

            CredentialDescriptor expected = new CredentialDescriptor(
                    "public-key", encoded(WebauthnTestData.credentialId()), List.of("internal", "usb"));
            assertThat(options.excludeCredentials()).containsExactly(expected, expected);
        }

        @Test
        void requiresUserVerificationWhenConfigured() {
            PasskeyOptionsFactory strict = new PasskeyOptionsFactory(WebauthnTestData.properties(true));

            PublicKeyCredentialCreationOptionsDTO options = strict.creation(
                    WebauthnTestData.challenge(), WebauthnTestData.userHandle(), EMAIL, DISPLAY_NAME, List.of());

            assertThat(options.authenticatorSelection().userVerification()).isEqualTo("required");
        }

        @Test
        void rejectsNullArguments() {
            byte[] challenge = WebauthnTestData.challenge();
            byte[] handle = WebauthnTestData.userHandle();

            assertThatThrownBy(() -> factory.creation(null, handle, EMAIL, DISPLAY_NAME, List.of()))
                    .isInstanceOf(NullPointerException.class).hasMessage("challenge");
            assertThatThrownBy(() -> factory.creation(challenge, null, EMAIL, DISPLAY_NAME, List.of()))
                    .isInstanceOf(NullPointerException.class).hasMessage("userHandle");
            assertThatThrownBy(() -> factory.creation(challenge, handle, null, DISPLAY_NAME, List.of()))
                    .isInstanceOf(NullPointerException.class).hasMessage("userName");
            assertThatThrownBy(() -> factory.creation(challenge, handle, EMAIL, null, List.of()))
                    .isInstanceOf(NullPointerException.class).hasMessage("displayName");
            assertThatThrownBy(() -> factory.creation(challenge, handle, EMAIL, DISPLAY_NAME, null))
                    .isInstanceOf(NullPointerException.class).hasMessage("existing");
        }
    }

    @Nested
    class Request {

        @Test
        void describesTheChallengeRelyingPartyAndAllowedCredentials() {
            PublicKeyCredentialRequestOptionsDTO options =
                    factory.request(WebauthnTestData.challenge(), List.of(WebauthnTestData.passkey()));

            assertThat(options.challenge()).isEqualTo(encoded(WebauthnTestData.challenge()));
            assertThat(options.rpId()).isEqualTo("localhost");
            assertThat(options.timeout()).isEqualTo(60_000L);
            assertThat(options.userVerification()).isEqualTo("preferred");
            assertThat(options.allowCredentials()).containsExactly(new CredentialDescriptor(
                    "public-key", encoded(WebauthnTestData.credentialId()), List.of("internal", "usb")));
        }

        @Test
        void emptyAllowListLetsTheAuthenticatorPickADiscoverableCredential() {
            PublicKeyCredentialRequestOptionsDTO options = factory.request(WebauthnTestData.challenge(), List.of());

            assertThat(options.allowCredentials()).isEmpty();
        }

        @Test
        void requiresUserVerificationWhenConfigured() {
            PasskeyOptionsFactory strict = new PasskeyOptionsFactory(WebauthnTestData.properties(true));

            assertThat(strict.request(WebauthnTestData.challenge(), List.of()).userVerification())
                    .isEqualTo("required");
        }

        @Test
        void rejectsNullArguments() {
            assertThatThrownBy(() -> factory.request(null, List.of()))
                    .isInstanceOf(NullPointerException.class).hasMessage("challenge");
            assertThatThrownBy(() -> factory.request(WebauthnTestData.challenge(), null))
                    .isInstanceOf(NullPointerException.class).hasMessage("allowed");
        }
    }
}
