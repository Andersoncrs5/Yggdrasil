package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.AAGUID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.ATTESTATION_FORMAT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EARLIER;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PHONE;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.NewCredential;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.VerifiedRegistration;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class PasskeyCredentialsTest {

    @Nested
    class ToNewCredential {

        @Test
        void copiesEveryVerifiedFieldAndTheClientProvidedHints() {
            VerifiedRegistration verified = WebauthnTestData.verifiedRegistration();

            NewCredential credential = PasskeyCredentials.toNewCredential(
                    verified, Optional.of(AuthenticatorAttachmentEnum.PLATFORM), Optional.of(true), DEVICE_ID);

            assertThat(credential.credentialId()).isEqualTo(verified.credentialId());
            assertThat(credential.publicKeyCose()).isEqualTo(verified.publicKeyCose());
            assertThat(credential.signCount()).isZero();
            assertThat(credential.aaguid()).isEqualTo(AAGUID);
            assertThat(credential.attestationFormat()).isEqualTo(ATTESTATION_FORMAT);
            assertThat(credential.attestationObject()).isEqualTo(verified.attestationObject());
            assertThat(credential.attestationClientDataJson()).isEqualTo(verified.clientDataJson());
            assertThat(credential.transports())
                    .containsExactlyInAnyOrder(AuthenticatorTransportEnum.INTERNAL, AuthenticatorTransportEnum.HYBRID);
            assertThat(credential.authenticatorAttachment()).isEqualTo(AuthenticatorAttachmentEnum.PLATFORM);
            assertThat(credential.discoverable()).isTrue();
            assertThat(credential.registeredDeviceId()).isEqualTo(DEVICE_ID);
            assertThat(credential.userVerified()).isTrue();
            assertThat(credential.backupEligible()).isTrue();
            assertThat(credential.backupState()).isTrue();
        }

        @Test
        void absentHintsAndDeviceBecomeNull() {
            NewCredential credential = PasskeyCredentials.toNewCredential(
                    WebauthnTestData.verifiedRegistration(), Optional.empty(), Optional.empty(), null);

            assertThat(credential.authenticatorAttachment()).isNull();
            assertThat(credential.discoverable()).isNull();
            assertThat(credential.registeredDeviceId()).isNull();
        }
    }

    @Nested
    class UserName {

        @Test
        void prefersTheEmail() {
            UserEntity user = UserEntity.register(USER_ID, PHONE, EMAIL, "Alice", EARLIER).requireData();

            assertThat(PasskeyCredentials.userName(user)).isEqualTo(EMAIL);
        }

        @Test
        void fallsBackToThePhone() {
            assertThat(PasskeyCredentials.userName(WebauthnTestData.phoneOnlyUser())).isEqualTo(PHONE);
        }

        @Test
        void fallsBackToTheUsernameAndThenToTheId() {
            UserEntity withUsername = UserEntity.builder()
                    .id(USER_ID).displayName("Alice").username("alice_01").build();
            UserEntity anonymous = UserEntity.builder().id(USER_ID).displayName("Alice").build();

            assertThat(PasskeyCredentials.userName(withUsername)).isEqualTo("alice_01");
            assertThat(PasskeyCredentials.userName(anonymous)).isEqualTo(USER_ID.toString());
        }
    }

    @Nested
    class Failures {

        @Test
        void invalidCeremonyIsAValidationErrorOnTheCeremonyId() {
            Result<Void> result = PasskeyCredentials.invalidCeremony();

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors())
                    .isEqualTo(Map.of("ceremonyId", List.of(PasskeyCredentials.INVALID_CEREMONY)));
        }

        @Test
        void invalidCredentialIsAValidationErrorOnTheCredential() {
            Result<Void> result = PasskeyCredentials.invalidCredential();

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors())
                    .isEqualTo(Map.of("credential", List.of(PasskeyCredentials.INVALID_CREDENTIAL)));
        }

        @Test
        void invalidLoginIsAGenericUnauthorizedWithoutValidationDetails() {
            Result<Void> result = PasskeyCredentials.invalidLogin();

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(result.getFirstError()).isEqualTo("Invalid passkey");
            assertThat(result.hasValidationErrors()).isFalse();
        }
    }

    @Test
    void isANonInstantiableUtilityClass() throws NoSuchMethodException {
        Constructor<PasskeyCredentials> constructor = PasskeyCredentials.class.getDeclaredConstructor();

        assertThat(Modifier.isFinal(PasskeyCredentials.class.getModifiers())).isTrue();
        assertThat(Modifier.isPrivate(constructor.getModifiers())).isTrue();
    }
}
