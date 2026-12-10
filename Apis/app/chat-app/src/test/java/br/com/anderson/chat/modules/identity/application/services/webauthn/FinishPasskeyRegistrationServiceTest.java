package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CREDENTIAL_JSON;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.LABEL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.MAX_PASSKEYS;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyRegistrationCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerificationException;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class FinishPasskeyRegistrationServiceTest {

    @Mock
    private WebauthnCeremonyStore ceremonyStore;
    @Mock
    private WebauthnVerifier verifier;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Captor
    private ArgumentCaptor<WebauthnCredentialEntity> credentialCaptor;

    private Clock clock;
    private FinishPasskeyRegistrationService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new FinishPasskeyRegistrationService(
                ceremonyStore, verifier, userRepository, credentialRepository, WebauthnTestData.properties(), clock);
    }

    private static FinishPasskeyRegistrationCommand command(String label) {
        return new FinishPasskeyRegistrationCommand(USER_ID, DEVICE_ID, CEREMONY_ID, CREDENTIAL_JSON,
                Optional.of(AuthenticatorAttachmentEnum.PLATFORM), Optional.of(true), Optional.ofNullable(label));
    }

    private static WebauthnCeremony registrationCeremony() {
        return WebauthnCeremony.registration(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID, DEVICE_ID);
    }

    private void givenCeremony(WebauthnCeremony ceremony) {
        when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(ceremony));
    }

    private void givenActiveUserBelowTheLimit() {
        givenCeremony(registrationCeremony());
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
        when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn((long) MAX_PASSKEYS - 1);
    }

    private void givenVerified() {
        when(verifier.verifyRegistration(eq(CREDENTIAL_JSON), aryEq(WebauthnTestData.challenge())))
                .thenReturn(WebauthnTestData.verifiedRegistration());
    }

    @Nested
    class Success {

        @Test
        void insertsTheVerifiedCredentialBoundToTheUserAndDevice() {
            givenActiveUserBelowTheLimit();
            givenVerified();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

            service.execute(command("  " + LABEL + "  "));

            verify(credentialRepository).insert(credentialCaptor.capture());
            WebauthnCredentialEntity saved = credentialCaptor.getValue();
            assertThat(saved.getUserId()).isEqualTo(USER_ID);
            assertThat(saved.getRegisteredDeviceId()).isEqualTo(DEVICE_ID);
            assertThat(saved.getCredentialId()).isEqualTo(WebauthnTestData.credentialId());
            assertThat(saved.getAuthenticatorAttachment()).isEqualTo(AuthenticatorAttachmentEnum.PLATFORM);
            assertThat(saved.getDiscoverable()).isTrue();
            assertThat(saved.getLabel()).isEqualTo(LABEL);
            assertThat(saved.getCreatedAt()).isEqualTo(NOW);
            assertThat(saved.getVersion()).isZero();
            assertThat(saved.isActive()).isTrue();
        }

        @Test
        void returnsCreatedWithTheViewOfThisDevice() {
            givenActiveUserBelowTheLimit();
            givenVerified();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

            Result<PasskeyDTO> result = service.execute(command(LABEL));

            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.requireData().label()).isEqualTo(LABEL);
            assertThat(result.requireData().registeredOnThisDevice()).isTrue();
            assertThat(result.requireData().synced()).isTrue();
            assertThat(result.requireData().createdAt()).isEqualTo(NOW);
        }

        @Test
        void consumesLocksCountsVerifiesThenInserts() {
            givenActiveUserBelowTheLimit();
            givenVerified();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

            service.execute(command(LABEL));

            InOrder order = inOrder(ceremonyStore, userRepository, credentialRepository, verifier);
            order.verify(ceremonyStore).consume(CEREMONY_ID);
            order.verify(userRepository).findByIdForUpdate(USER_ID);
            order.verify(credentialRepository).countActiveByUserId(USER_ID);
            order.verify(verifier).verifyRegistration(eq(CREDENTIAL_JSON), aryEq(WebauthnTestData.challenge()));
            order.verify(credentialRepository).insert(any(WebauthnCredentialEntity.class));
            verifyNoMoreInteractions(ceremonyStore, userRepository, credentialRepository, verifier);
        }
    }

    @Nested
    class InvalidCeremony {

        @Test
        void missingOrExpiredCeremonyIsRejectedBeforeAnyLookup() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.empty());

            Result<PasskeyDTO> result = service.execute(command(LABEL));

            assertThat(result.getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(userRepository, credentialRepository, verifier);
        }

        @Test
        void ceremonyOfAnotherTypeIsRejected() {
            givenCeremony(WebauthnCeremony.enrollment(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(userRepository, credentialRepository, verifier);
        }

        @Test
        void ceremonyStartedByAnotherUserIsRejected() {
            givenCeremony(WebauthnCeremony.registration(CEREMONY_ID, WebauthnTestData.challenge(), OTHER_USER_ID, DEVICE_ID));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(userRepository, credentialRepository, verifier);
        }

        @Test
        void ceremonyStartedOnAnotherDeviceIsRejected() {
            givenCeremony(WebauthnCeremony.registration(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID, OTHER_DEVICE_ID));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(userRepository, credentialRepository, verifier);
        }
    }

    @Nested
    class UserAndLimit {

        @Test
        void userBannedOrDeletedSinceTheStartIsUnauthorized() {
            givenCeremony(registrationCeremony());
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.deletedUser()));

            Result<PasskeyDTO> result = service.execute(command(LABEL));

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(result.getFirstError()).isEqualTo(FinishPasskeyRegistrationService.USER_CANNOT_REGISTER);
            verifyNoInteractions(credentialRepository, verifier);
        }

        @Test
        void missingUserIsUnauthorized() {
            givenCeremony(registrationCeremony());
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.empty());

            assertThat(service.execute(command(LABEL)).getStatus()).isEqualTo(401);
            verifyNoInteractions(credentialRepository, verifier);
        }

        @Test
        void limitReachedSinceTheStartIsAConflictAndTheResponseIsNotVerified() {
            givenCeremony(registrationCeremony());
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
            when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn((long) MAX_PASSKEYS);

            Result<PasskeyDTO> result = service.execute(command(LABEL));

            assertThat(result.getStatus()).isEqualTo(409);
            verifyNoInteractions(verifier);
            verify(credentialRepository, never()).insert(any());
        }
    }

    @Nested
    class InvalidCredential {

        @Test
        void verificationFailureIsAValidationErrorOnTheCredential() {
            givenActiveUserBelowTheLimit();
            when(verifier.verifyRegistration(anyString(), any()))
                    .thenThrow(new WebauthnVerificationException("bad signature", new IllegalStateException()));

            Result<PasskeyDTO> result = service.execute(command(LABEL));

            assertThat(result.getValidationErrors()).containsKey("credential");
            verify(credentialRepository, never()).insert(any());
        }

        @Test
        void credentialRejectedByTheDomainIsAValidationErrorOnTheCredential() {
            givenActiveUserBelowTheLimit();
            when(verifier.verifyRegistration(anyString(), any()))
                    .thenReturn(WebauthnTestData.verifiedRegistration(WebauthnTestData.bytes(8, 1)));

            Result<PasskeyDTO> result = service.execute(command(LABEL));

            assertThat(result.getValidationErrors()).containsKey("credential");
            verify(credentialRepository, never()).insert(any());
        }

        @Test
        void labelTooLongIsAValidationErrorOnTheLabel() {
            givenActiveUserBelowTheLimit();
            givenVerified();

            Result<PasskeyDTO> result = service.execute(command("x".repeat(WebauthnCredentialEntity.LABEL_MAX_LENGTH + 1)));

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors()).containsKey("label");
            verify(credentialRepository, never()).insert(any());
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(clock, ceremonyStore, verifier, userRepository, credentialRepository);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = FinishPasskeyRegistrationService.class
                    .getMethod("execute", FinishPasskeyRegistrationCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
