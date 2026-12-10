package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CREDENTIAL_JSON;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DISPLAY_NAME;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.LABEL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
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

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeySignUpCommand;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.PasskeyDeviceData;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony.SignUpProfile;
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
class FinishPasskeySignUpServiceTest {

    private static final PasskeyDeviceData DEVICE_DATA = WebauthnTestData.newDeviceData();

    @Mock
    private WebauthnCeremonyStore ceremonyStore;
    @Mock
    private WebauthnVerifier verifier;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Mock
    private PasskeySessionIssuer sessionIssuer;
    @Captor
    private ArgumentCaptor<UserEntity> userCaptor;
    @Captor
    private ArgumentCaptor<DeviceEntity> deviceCaptor;
    @Captor
    private ArgumentCaptor<WebauthnCredentialEntity> credentialCaptor;

    private Clock clock;
    private FinishPasskeySignUpService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new FinishPasskeySignUpService(ceremonyStore, verifier, userRepository, deviceRepository,
                credentialRepository, sessionIssuer, clock);
    }

    private static FinishPasskeySignUpCommand command(String label, PasskeyDeviceData device) {
        return new FinishPasskeySignUpCommand(CEREMONY_ID, CREDENTIAL_JSON,
                Optional.of(AuthenticatorAttachmentEnum.PLATFORM), Optional.of(true), Optional.ofNullable(label), device);
    }

    private static FinishPasskeySignUpCommand command() {
        return command(LABEL, DEVICE_DATA);
    }

    private static WebauthnCeremony signUpCeremony(SignUpProfile profile) {
        return WebauthnCeremony.signUp(CEREMONY_ID, WebauthnTestData.challenge(), USER_ID, profile);
    }

    private static SignUpProfile profile() {
        return new SignUpProfile(null, EMAIL, DISPLAY_NAME, WebauthnTestData.userHandle());
    }

    private void givenVerifiedSignUp() {
        when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(signUpCeremony(profile())));
        when(verifier.verifyRegistration(eq(CREDENTIAL_JSON), aryEq(WebauthnTestData.challenge())))
                .thenReturn(WebauthnTestData.verifiedRegistration());
    }

    private void stubInsertsEcho() {
        when(userRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(deviceRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(credentialRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class Success {

        @Test
        void createsTheUserWithTheReservedIdProfileAndHandle() {
            givenVerifiedSignUp();
            stubInsertsEcho();
            when(sessionIssuer.issue(any(), any(), any())).thenReturn(Result.ok(WebauthnTestData.tokens()));

            service.execute(command());

            verify(userRepository).insert(userCaptor.capture());
            UserEntity user = userCaptor.getValue();
            assertThat(user.getId()).isEqualTo(USER_ID);
            assertThat(user.getEmail()).isEqualTo(EMAIL);
            assertThat(user.getPhone()).isNull();
            assertThat(user.getDisplayName()).isEqualTo(DISPLAY_NAME);
            assertThat(user.getWebauthnUserHandle()).isEqualTo(WebauthnTestData.userHandle());
            assertThat(user.getCreatedAt()).isEqualTo(NOW);
            assertThat(user.canLogin()).isTrue();
        }

        @Test
        void createsTheFirstDeviceFromTheCommand() {
            givenVerifiedSignUp();
            stubInsertsEcho();
            when(sessionIssuer.issue(any(), any(), any())).thenReturn(Result.ok(WebauthnTestData.tokens()));

            service.execute(command());

            verify(deviceRepository).insert(deviceCaptor.capture());
            DeviceEntity device = deviceCaptor.getValue();
            assertThat(device.getUserId()).isEqualTo(USER_ID);
            assertThat(device.getPlatform()).isEqualTo(DevicePlatformEnum.ANDROID);
            assertThat(device.getName()).isEqualTo("Pixel 9");
            assertThat(device.getAppVersion()).isEqualTo("2.0.0");
            assertThat(device.getCreatedAt()).isEqualTo(NOW);
        }

        @Test
        void bindsTheCredentialToTheNewDeviceAndOpensASessionOnIt() {
            givenVerifiedSignUp();
            stubInsertsEcho();
            when(sessionIssuer.issue(any(), any(), any())).thenReturn(Result.ok(WebauthnTestData.tokens()));

            Result<AuthTokensDTO> result = service.execute(command());

            verify(deviceRepository).insert(deviceCaptor.capture());
            verify(credentialRepository).insert(credentialCaptor.capture());
            DeviceEntity device = deviceCaptor.getValue();
            WebauthnCredentialEntity credential = credentialCaptor.getValue();
            assertThat(credential.getUserId()).isEqualTo(USER_ID);
            assertThat(credential.getRegisteredDeviceId()).isEqualTo(device.getId());
            assertThat(credential.getLabel()).isEqualTo(LABEL);
            assertThat(credential.isDiscoverable()).isTrue();
            verify(sessionIssuer).issue(USER_ID, device.getId(), NOW);

            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.requireData()).isEqualTo(WebauthnTestData.tokens());
        }

        @Test
        void persistsUserThenDeviceThenCredentialThenIssuesTheSession() {
            givenVerifiedSignUp();
            stubInsertsEcho();
            when(sessionIssuer.issue(any(), any(), any())).thenReturn(Result.ok(WebauthnTestData.tokens()));

            service.execute(command());

            InOrder order = inOrder(ceremonyStore, verifier, userRepository, deviceRepository, credentialRepository,
                    sessionIssuer);
            order.verify(ceremonyStore).consume(CEREMONY_ID);
            order.verify(verifier).verifyRegistration(eq(CREDENTIAL_JSON), any());
            order.verify(userRepository).insert(any(UserEntity.class));
            order.verify(deviceRepository).insert(any(DeviceEntity.class));
            order.verify(credentialRepository).insert(any(WebauthnCredentialEntity.class));
            order.verify(sessionIssuer).issue(any(), any(), any());
            verifyNoMoreInteractions(ceremonyStore, verifier, userRepository, deviceRepository, credentialRepository,
                    sessionIssuer);
        }

        @Test
        void sessionFailureIsReturnedAsIs() {
            givenVerifiedSignUp();
            stubInsertsEcho();
            Result<AuthTokensDTO> failure = Result.notFound("Device not found");
            when(sessionIssuer.issue(any(), any(), any())).thenReturn(failure);

            assertThat(service.execute(command())).isSameAs(failure);
        }
    }

    @Nested
    class Rejections {

        @Test
        void missingCeremonyCreatesNothing() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.empty());

            assertThat(service.execute(command()).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(verifier, userRepository, deviceRepository, credentialRepository, sessionIssuer);
        }

        @Test
        void loginCeremonyCannotBeUsedToSignUp() {
            when(ceremonyStore.consume(CEREMONY_ID))
                    .thenReturn(Optional.of(WebauthnCeremony.authentication(CEREMONY_ID, WebauthnTestData.challenge())));

            assertThat(service.execute(command()).getValidationErrors()).containsKey("ceremonyId");
            verifyNoInteractions(verifier, userRepository, deviceRepository, credentialRepository, sessionIssuer);
        }

        @Test
        void verificationFailureCreatesNothing() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(signUpCeremony(profile())));
            when(verifier.verifyRegistration(anyString(), any()))
                    .thenThrow(new WebauthnVerificationException("bad origin", new IllegalStateException()));

            assertThat(service.execute(command()).getValidationErrors()).containsKey("credential");
            verifyNoInteractions(userRepository, deviceRepository, credentialRepository, sessionIssuer);
        }

        @Test
        void invalidStoredProfileCreatesNothing() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(signUpCeremony(
                    new SignUpProfile("40028922", null, DISPLAY_NAME, WebauthnTestData.userHandle()))));
            when(verifier.verifyRegistration(anyString(), any())).thenReturn(WebauthnTestData.verifiedRegistration());

            Result<AuthTokensDTO> result = service.execute(command());

            assertThat(result.getValidationErrors()).containsKey("phone");
            verifyNoInteractions(userRepository, deviceRepository, credentialRepository, sessionIssuer);
        }

        @Test
        void invalidDeviceDataStopsBeforeTheDeviceAndCredentialAreInserted() {
            givenVerifiedSignUp();
            when(userRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            PasskeyDeviceData invalid = new PasskeyDeviceData(
                    Optional.empty(), DevicePlatformEnum.IOS, Optional.of("n".repeat(65)), Optional.empty());

            Result<AuthTokensDTO> result = service.execute(command(LABEL, invalid));

            assertThat(result.getValidationErrors()).containsKey("name");
            verifyNoInteractions(deviceRepository, credentialRepository, sessionIssuer);
        }

        @Test
        void credentialRejectedByTheDomainOpensNoSession() {
            when(ceremonyStore.consume(CEREMONY_ID)).thenReturn(Optional.of(signUpCeremony(profile())));
            when(verifier.verifyRegistration(anyString(), any()))
                    .thenReturn(WebauthnTestData.verifiedRegistration(WebauthnTestData.bytes(2, 1)));
            when(userRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(deviceRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

            assertThat(service.execute(command()).getValidationErrors()).containsKey("credential");
            verify(credentialRepository, never()).insert(any());
            verifyNoInteractions(sessionIssuer);
        }

        @Test
        void labelTooLongOpensNoSession() {
            givenVerifiedSignUp();
            when(userRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(deviceRepository.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

            Result<AuthTokensDTO> result =
                    service.execute(command("x".repeat(WebauthnCredentialEntity.LABEL_MAX_LENGTH + 1), DEVICE_DATA));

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
            verifyNoInteractions(clock, ceremonyStore, verifier, userRepository, deviceRepository);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = FinishPasskeySignUpService.class.getMethod("execute", FinishPasskeySignUpCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
