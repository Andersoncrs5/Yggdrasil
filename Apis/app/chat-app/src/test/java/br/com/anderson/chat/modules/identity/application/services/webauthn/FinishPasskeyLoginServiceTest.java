package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CREDENTIAL_JSON;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyLoginCommand;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.PasskeyDeviceData;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerificationException;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.AssertionIdentity;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.StoredCredential;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.VerifiedAssertion;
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
class FinishPasskeyLoginServiceTest {

    private static final PasskeyDeviceData DEVICE_DATA = WebauthnTestData.deviceData(DEVICE_ID, "1.0.0");
    private static final FinishPasskeyLoginCommand COMMAND =
            new FinishPasskeyLoginCommand(CEREMONY_ID, CREDENTIAL_JSON, DEVICE_DATA);
    private static final long STORED_SIGN_COUNT = 5L;

    @Mock
    private WebauthnCeremonyStore ceremonyStore;
    @Mock
    private WebauthnVerifier verifier;
    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasskeyDeviceResolver deviceResolver;
    @Mock
    private PasskeySessionIssuer sessionIssuer;
    @Captor
    private ArgumentCaptor<StoredCredential> storedCaptor;

    private Clock clock;
    private FinishPasskeyLoginService service;
    private WebauthnCredentialEntity credential;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new FinishPasskeyLoginService(ceremonyStore, verifier, credentialRepository, userRepository,
                deviceResolver, sessionIssuer, clock);
        credential = WebauthnTestData.passkey();
    }

    // ---------------------------------------------------------------------------------
    // Arrange helpers: each one builds on the previous step of the ceremony
    // ---------------------------------------------------------------------------------

    private void givenCeremony() {
        when(ceremonyStore.consume(CEREMONY_ID))
                .thenReturn(Optional.of(WebauthnCeremony.authentication(CEREMONY_ID, WebauthnTestData.challenge())));
    }

    private void givenIdentity(byte[] userHandle) {
        givenCeremony();
        when(verifier.readAssertion(CREDENTIAL_JSON))
                .thenReturn(new AssertionIdentity(WebauthnTestData.credentialId(), userHandle));
    }

    private void givenKnownCredential(byte[] userHandle) {
        givenIdentity(userHandle);
        when(credentialRepository.findActiveByCredentialId(aryEq(WebauthnTestData.credentialId())))
                .thenReturn(Optional.of(credential));
    }

    private void givenActiveOwner(byte[] userHandle) {
        givenKnownCredential(userHandle);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
    }

    private void givenVerifiedAssertion(VerifiedAssertion assertion) {
        givenActiveOwner(WebauthnTestData.userHandle());
        when(verifier.verifyAssertion(eq(CREDENTIAL_JSON), aryEq(WebauthnTestData.challenge()), any()))
                .thenReturn(assertion);
    }

    private void givenRecordedUse(VerifiedAssertion assertion) {
        givenVerifiedAssertion(assertion);
        when(credentialRepository.recordUse(eq(PASSKEY_ID), anyLong(), anyLong(), anyBoolean(), anyBoolean(), eq(NOW)))
                .thenReturn(true);
    }

    private void givenFullLogin() {
        givenRecordedUse(new VerifiedAssertion(STORED_SIGN_COUNT + 1, true, true, true));
        when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.ok(WebauthnTestData.device()));
        when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(Result.ok(WebauthnTestData.tokens()));
    }

    private static void assertInvalidLogin(Result<AuthTokensDTO> result) {
        assertThat(result.getStatus()).isEqualTo(401);
        assertThat(result.getFirstError()).isEqualTo(PasskeyCredentials.INVALID_LOGIN);
        assertThat(result.hasValidationErrors()).isFalse();
    }

    @Nested
    class Success {

        @Test
        void returnsTheSessionOfTheResolvedDevice() {
            givenFullLogin();

            Result<AuthTokensDTO> result = service.execute(COMMAND);

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isEqualTo(WebauthnTestData.tokens());
            verify(sessionIssuer).issue(USER_ID, DEVICE_ID, NOW);
        }

        @Test
        void verifiesAgainstTheStoredAttestationAndTransports() {
            givenFullLogin();

            service.execute(COMMAND);

            verify(verifier).verifyAssertion(eq(CREDENTIAL_JSON), aryEq(WebauthnTestData.challenge()),
                    storedCaptor.capture());
            StoredCredential stored = storedCaptor.getValue();
            assertThat(stored.attestationObject()).isEqualTo(WebauthnTestData.bytes(120, 11));
            assertThat(stored.clientDataJson()).isEqualTo(WebauthnTestData.bytes(90, 13));
            assertThat(stored.transports())
                    .containsExactlyInAnyOrder(AuthenticatorTransportEnum.INTERNAL, AuthenticatorTransportEnum.USB);
        }

        @Test
        void recordsTheUseWithOptimisticSignCountCheck() {
            givenFullLogin();

            service.execute(COMMAND);

            verify(credentialRepository).recordUse(PASSKEY_ID, STORED_SIGN_COUNT, STORED_SIGN_COUNT + 1, true, true, NOW);
            assertThat(credential.getSignCount()).isEqualTo(STORED_SIGN_COUNT + 1);
            assertThat(credential.getLastUsedAt()).isEqualTo(NOW);
            assertThat(credential.isUvInitialized()).isTrue();
        }

        @Test
        void authenticatorsWithoutSignCounterAreAccepted() {
            credential = WebauthnTestData.passkey(PASSKEY_ID, USER_ID, WebauthnTestData.newCredential(0L, true, true));
            givenRecordedUse(new VerifiedAssertion(0L, false, true, false));
            when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.ok(WebauthnTestData.device()));
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(Result.ok(WebauthnTestData.tokens()));

            assertThat(service.execute(COMMAND).isSuccess()).isTrue();
            verify(credentialRepository).recordUse(PASSKEY_ID, 0L, 0L, false, false, NOW);
        }

        @Test
        void nonDiscoverableCredentialWithoutUserHandleIsAccepted() {
            givenKnownCredential(null);
            when(userRepository.findById(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
            when(verifier.verifyAssertion(anyString(), any(), any()))
                    .thenReturn(new VerifiedAssertion(STORED_SIGN_COUNT + 1, true, true, false));
            when(credentialRepository.recordUse(any(), anyLong(), anyLong(), anyBoolean(), anyBoolean(), any()))
                    .thenReturn(true);
            when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.ok(WebauthnTestData.device()));
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(Result.ok(WebauthnTestData.tokens()));

            assertThat(service.execute(COMMAND).isSuccess()).isTrue();
        }

        @Test
        void followsTheCeremonyStepsInOrder() {
            givenFullLogin();

            service.execute(COMMAND);

            InOrder order = inOrder(ceremonyStore, verifier, credentialRepository, userRepository, deviceResolver,
                    sessionIssuer);
            order.verify(ceremonyStore).consume(CEREMONY_ID);
            order.verify(verifier).readAssertion(CREDENTIAL_JSON);
            order.verify(credentialRepository).findActiveByCredentialId(any());
            order.verify(userRepository).findById(USER_ID);
            order.verify(verifier).verifyAssertion(anyString(), any(), any());
            order.verify(credentialRepository).recordUse(any(), anyLong(), anyLong(), anyBoolean(), anyBoolean(), any());
            order.verify(deviceResolver).resolve(USER_ID, DEVICE_DATA, NOW);
            order.verify(sessionIssuer).issue(USER_ID, DEVICE_ID, NOW);
            verifyNoMoreInteractions(ceremonyStore, verifier, credentialRepository, userRepository, deviceResolver,
                    sessionIssuer);
        }
    }

    @Nested
    class EveryFailureLooksTheSame {

        @Test
        void missingCeremony() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.empty());

            assertInvalidLogin(service.execute(COMMAND));
            verifyNoInteractions(verifier, credentialRepository, userRepository, deviceResolver, sessionIssuer);
        }

        @Test
        void ceremonyOfAnotherType() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(
                    WebauthnCeremony.enrollment(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID)));

            assertInvalidLogin(service.execute(COMMAND));
            verifyNoInteractions(verifier, credentialRepository);
        }

        @Test
        void unreadableAssertion() {
            givenCeremony();
            when(verifier.readAssertion(CREDENTIAL_JSON))
                    .thenThrow(new WebauthnVerificationException("malformed", new IllegalArgumentException()));

            assertInvalidLogin(service.execute(COMMAND));
            verifyNoInteractions(credentialRepository, userRepository);
        }

        @Test
        void unknownOrRevokedCredential() {
            givenIdentity(WebauthnTestData.userHandle());
            when(credentialRepository.findActiveByCredentialId(any())).thenReturn(Optional.empty());

            assertInvalidLogin(service.execute(COMMAND));
            verifyNoInteractions(userRepository);
            verify(verifier, never()).verifyAssertion(anyString(), any(), any());
        }

        @Test
        void ownerMissing() {
            givenKnownCredential(WebauthnTestData.userHandle());
            when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

            assertInvalidLogin(service.execute(COMMAND));
            verify(verifier, never()).verifyAssertion(anyString(), any(), any());
        }

        @Test
        void ownerThatCannotLogin() {
            givenKnownCredential(WebauthnTestData.userHandle());
            when(userRepository.findById(USER_ID)).thenReturn(Optional.of(WebauthnTestData.deletedUser()));

            assertInvalidLogin(service.execute(COMMAND));
            verify(verifier, never()).verifyAssertion(anyString(), any(), any());
        }

        @Test
        void userHandleOfAnotherAccount() {
            givenActiveOwner(WebauthnTestData.bytes(32, 99));

            assertInvalidLogin(service.execute(COMMAND));
            verify(verifier, never()).verifyAssertion(anyString(), any(), any());
        }

        @Test
        void credentialWithoutStoredAttestation() {
            credential = WebauthnTestData.passkey(PASSKEY_ID, USER_ID, WebauthnTestData.newCredential(5L, true, false));
            givenActiveOwner(WebauthnTestData.userHandle());

            assertInvalidLogin(service.execute(COMMAND));
            verify(verifier, never()).verifyAssertion(anyString(), any(), any());
        }

        @Test
        void signatureVerificationFailure() {
            givenActiveOwner(WebauthnTestData.userHandle());
            when(verifier.verifyAssertion(anyString(), any(), any()))
                    .thenThrow(new WebauthnVerificationException("bad signature", new IllegalStateException()));

            assertInvalidLogin(service.execute(COMMAND));
            verify(credentialRepository, never())
                    .recordUse(any(), anyLong(), anyLong(), anyBoolean(), anyBoolean(), any());
            verifyNoInteractions(deviceResolver, sessionIssuer);
        }

        @Test
        void suspectedCloneDoesNotRecordTheUseNorOpenASession() {
            givenVerifiedAssertion(new VerifiedAssertion(STORED_SIGN_COUNT - 1, true, true, true));

            assertInvalidLogin(service.execute(COMMAND));
            assertThat(credential.getSignCount()).isEqualTo(STORED_SIGN_COUNT);
            assertThat(credential.getLastUsedAt()).isNull();
            verify(credentialRepository, never())
                    .recordUse(any(), anyLong(), anyLong(), anyBoolean(), anyBoolean(), any());
            verifyNoInteractions(deviceResolver, sessionIssuer);
        }

        @Test
        void repeatedSignCountIsAlsoTreatedAsAClone() {
            givenVerifiedAssertion(new VerifiedAssertion(STORED_SIGN_COUNT, true, true, true));

            assertInvalidLogin(service.execute(COMMAND));
            verifyNoInteractions(deviceResolver, sessionIssuer);
        }

        @Test
        void backupEligibilityChangedSinceRegistration() {
            givenVerifiedAssertion(new VerifiedAssertion(STORED_SIGN_COUNT + 1, true, false, false));

            assertInvalidLogin(service.execute(COMMAND));
            verify(credentialRepository, never())
                    .recordUse(any(), anyLong(), anyLong(), anyBoolean(), anyBoolean(), any());
        }

        @Test
        void concurrentLoginWonTheSignCountRace() {
            givenVerifiedAssertion(new VerifiedAssertion(STORED_SIGN_COUNT + 1, true, true, true));
            when(credentialRepository.recordUse(any(), anyLong(), anyLong(), anyBoolean(), anyBoolean(), any()))
                    .thenReturn(false);

            assertInvalidLogin(service.execute(COMMAND));
            verifyNoInteractions(deviceResolver, sessionIssuer);
        }
    }

    @Nested
    class DownstreamFailures {

        @Test
        void deviceFailureIsPropagatedWithoutASession() {
            givenRecordedUse(new VerifiedAssertion(STORED_SIGN_COUNT + 1, true, true, true));
            when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.forbidden("Device is revoked"));

            Result<AuthTokensDTO> result = service.execute(COMMAND);

            assertThat(result.getStatus()).isEqualTo(403);
            verifyNoInteractions(sessionIssuer);
        }

        @Test
        void sessionFailureIsReturnedAsIs() {
            givenRecordedUse(new VerifiedAssertion(STORED_SIGN_COUNT + 1, true, true, true));
            when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.ok(WebauthnTestData.device()));
            Result<AuthTokensDTO> failure = Result.notFound("Device not found");
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(failure);

            assertThat(service.execute(COMMAND)).isSameAs(failure);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(clock, ceremonyStore, verifier, credentialRepository, userRepository);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = FinishPasskeyLoginService.class.getMethod("execute", FinishPasskeyLoginCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
