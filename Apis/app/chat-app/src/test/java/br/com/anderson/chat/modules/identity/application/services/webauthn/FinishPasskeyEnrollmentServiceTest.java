package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CREDENTIAL_JSON;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.LABEL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.MAX_PASSKEYS;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyEnrollmentCommand;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.PasskeyDeviceData;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class FinishPasskeyEnrollmentServiceTest {

    private static final PasskeyDeviceData DEVICE_DATA = WebauthnTestData.newDeviceData();

    @Mock
    private WebauthnCeremonyStore ceremonyStore;
    @Mock
    private WebauthnVerifier verifier;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Mock
    private PasskeyDeviceResolver deviceResolver;
    @Mock
    private PasskeySessionIssuer sessionIssuer;
    @Captor
    private ArgumentCaptor<WebauthnCredentialEntity> credentialCaptor;

    private Clock clock;
    private FinishPasskeyEnrollmentService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new FinishPasskeyEnrollmentService(ceremonyStore, verifier, userRepository, credentialRepository,
                deviceResolver, sessionIssuer, WebauthnTestData.properties(), clock);
    }

    private static FinishPasskeyEnrollmentCommand command(String label) {
        return new FinishPasskeyEnrollmentCommand(CEREMONY_ID, CREDENTIAL_JSON,
                Optional.of(AuthenticatorAttachmentEnum.CROSS_PLATFORM), Optional.of(false),
                Optional.ofNullable(label), DEVICE_DATA);
    }

    private void givenEnrollableUser() {
        when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(
                WebauthnCeremony.enrollment(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID)));
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
        when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn(0L);
    }

    private void givenVerifiedOnResolvedDevice() {
        when(verifier.verifyRegistration(eq(CREDENTIAL_JSON), aryEq(WebauthnTestData.challenge())))
                .thenReturn(WebauthnTestData.verifiedRegistration());
        when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.ok(WebauthnTestData.device()));
    }

    @Nested
    class Success {

        @Test
        void insertsTheCredentialOnTheResolvedDeviceAndOpensASession() {
            givenEnrollableUser();
            givenVerifiedOnResolvedDevice();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(Result.ok(WebauthnTestData.tokens()));

            Result<AuthTokensDTO> result = service.execute(command(LABEL));

            verify(credentialRepository).insert(credentialCaptor.capture());
            WebauthnCredentialEntity saved = credentialCaptor.getValue();
            assertThat(saved.getUserId()).isEqualTo(USER_ID);
            assertThat(saved.getRegisteredDeviceId()).isEqualTo(DEVICE_ID);
            assertThat(saved.getAuthenticatorAttachment()).isEqualTo(AuthenticatorAttachmentEnum.CROSS_PLATFORM);
            assertThat(saved.getDiscoverable()).isFalse();
            assertThat(saved.getLabel()).isEqualTo(LABEL);
            assertThat(saved.getCreatedAt()).isEqualTo(NOW);

            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.requireData()).isEqualTo(WebauthnTestData.tokens());
        }

        @Test
        void followsTheExpectedOrder() {
            givenEnrollableUser();
            givenVerifiedOnResolvedDevice();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(Result.ok(WebauthnTestData.tokens()));

            service.execute(command(LABEL));

            InOrder order = inOrder(ceremonyStore, userRepository, credentialRepository, verifier, deviceResolver,
                    sessionIssuer);
            order.verify(ceremonyStore).consume(CEREMONY_ID);
            order.verify(userRepository).findByIdForUpdate(USER_ID);
            order.verify(credentialRepository).countActiveByUserId(USER_ID);
            order.verify(verifier).verifyRegistration(eq(CREDENTIAL_JSON), any());
            order.verify(deviceResolver).resolve(USER_ID, DEVICE_DATA, NOW);
            order.verify(credentialRepository).insert(any(WebauthnCredentialEntity.class));
            order.verify(sessionIssuer).issue(USER_ID, DEVICE_ID, NOW);
            verifyNoMoreInteractions(ceremonyStore, userRepository, credentialRepository, verifier, deviceResolver,
                    sessionIssuer);
        }

        @Test
        void sessionFailureIsReturnedAsIsSoTheTransactionRollsBack() {
            givenEnrollableUser();
            givenVerifiedOnResolvedDevice();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            Result<AuthTokensDTO> failure = Result.notFound("Device not found");
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(failure);

            assertThat(service.execute(command(LABEL))).isSameAs(failure);
        }
    }

    @Nested
    class Rejections {

        @Test
        void missingCeremonyIsRejectedBeforeTouchingTheUser() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.empty());

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(userRepository, credentialRepository, verifier, deviceResolver, sessionIssuer);
        }

        @Test
        void registrationCeremonyCannotBeUsedToEnroll() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(
                    WebauthnCeremony.registration(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID, DEVICE_ID)));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(userRepository, credentialRepository, verifier);
        }

        @Test
        void userThatCannotLoginAnymoreInvalidatesTheCeremony() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(
                    WebauthnCeremony.enrollment(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID)));
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.deletedUser()));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(credentialRepository, verifier, deviceResolver, sessionIssuer);
        }

        @Test
        void limitReachedIsAConflict() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(
                    WebauthnCeremony.enrollment(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID)));
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
            when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn((long) MAX_PASSKEYS);

            assertThat(service.execute(command(LABEL)).getStatus()).isEqualTo(409);
            verifyNoInteractions(verifier, deviceResolver, sessionIssuer);
        }

        @Test
        void verificationFailureCreatesNoDeviceAndNoCredential() {
            givenEnrollableUser();
            when(verifier.verifyRegistration(anyString(), any()))
                    .thenThrow(new WebauthnVerificationException("bad attestation", new IllegalStateException()));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("credential");
            verifyNoInteractions(deviceResolver, sessionIssuer);
            verify(credentialRepository, never()).insert(any());
        }

        @Test
        void deviceFailureIsPropagated() {
            givenEnrollableUser();
            when(verifier.verifyRegistration(anyString(), any())).thenReturn(WebauthnTestData.verifiedRegistration());
            when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW))
                    .thenReturn(Result.validation(Map.of("name", List.of("exceeds the allowed size"))));

            Result<AuthTokensDTO> result = service.execute(command(LABEL));

            assertThat(result.getValidationErrors()).containsKey("name");
            verify(credentialRepository, never()).insert(any());
            verifyNoInteractions(sessionIssuer);
        }

        @Test
        void credentialRejectedByTheDomainOpensNoSession() {
            givenEnrollableUser();
            when(verifier.verifyRegistration(anyString(), any()))
                    .thenReturn(WebauthnTestData.verifiedRegistration(WebauthnTestData.bytes(4, 1)));
            when(deviceResolver.resolve(USER_ID, DEVICE_DATA, NOW)).thenReturn(Result.ok(WebauthnTestData.device()));

            assertThat(service.execute(command(LABEL)).getValidationErrors()).containsKey("credential");
            verify(credentialRepository, never()).insert(any());
            verifyNoInteractions(sessionIssuer);
        }

        @Test
        void labelTooLongOpensNoSession() {
            givenEnrollableUser();
            givenVerifiedOnResolvedDevice();

            Result<AuthTokensDTO> result =
                    service.execute(command("x".repeat(WebauthnCredentialEntity.LABEL_MAX_LENGTH + 1)));

            assertThat(result.getValidationErrors()).containsKey("label");
            verify(credentialRepository, never()).insert(any());
            verifyNoInteractions(sessionIssuer);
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
            Method execute = FinishPasskeyEnrollmentService.class
                    .getMethod("execute", FinishPasskeyEnrollmentCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }

        @Test
        void resolverReceivesTheExactDeviceDataOfTheCommand() {
            givenEnrollableUser();
            givenVerifiedOnResolvedDevice();
            when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(sessionIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(Result.ok(WebauthnTestData.tokens()));

            service.execute(command(LABEL));

            verify(deviceResolver).resolve(eq(USER_ID), same(DEVICE_DATA), eq(NOW));
        }
    }
}
