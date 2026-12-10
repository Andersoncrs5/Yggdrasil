package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_TTL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DISPLAY_NAME;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.MAX_PASSKEYS;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PHONE;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeyRegistrationCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyTypeEnum;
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
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

@ExtendWith(MockitoExtension.class)
class StartPasskeyRegistrationServiceTest {

    private static final StartPasskeyRegistrationCommand COMMAND = new StartPasskeyRegistrationCommand(USER_ID, DEVICE_ID);
    private static final byte[] NEW_HANDLE = WebauthnTestData.bytes(32, 21);

    @Mock
    private UserRepository userRepository;
    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Mock
    private WebauthnCeremonyStore ceremonyStore;
    @Mock
    private ChallengeGenerator challengeGenerator;
    @Mock
    private PasskeyOptionsFactory optionsFactory;
    @Mock
    private PublicKeyCredentialCreationOptionsDTO options;
    @Captor
    private ArgumentCaptor<WebauthnCeremony> ceremonyCaptor;

    private Clock clock;
    private StartPasskeyRegistrationService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new StartPasskeyRegistrationService(userRepository, credentialRepository, ceremonyStore,
                challengeGenerator, optionsFactory, WebauthnTestData.properties(), clock);
    }

    private UserEntity givenUser(UserEntity user, List<WebauthnCredentialEntity> existing) {
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(credentialRepository.findAllActiveByUserId(USER_ID)).thenReturn(existing);
        return user;
    }

    private void stubOptions() {
        when(optionsFactory.creation(any(), any(), anyString(), anyString(), anyList())).thenReturn(options);
    }

    private static List<WebauthnCredentialEntity> passkeys(int count) {
        return IntStream.range(0, count).mapToObj(i -> WebauthnTestData.passkey(UUID.randomUUID(), USER_ID)).toList();
    }

    @Nested
    class Success {

        @Test
        void storesARegistrationCeremonyBoundToTheUserAndDevice() {
            givenUser(WebauthnTestData.userWithHandle(), List.of());
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(COMMAND);

            verify(ceremonyStore).save(ceremonyCaptor.capture(), eq(CEREMONY_TTL));
            WebauthnCeremony ceremony = ceremonyCaptor.getValue();
            assertThat(ceremony.type()).isEqualTo(WebauthnCeremonyTypeEnum.REGISTRATION);
            assertThat(ceremony.userId()).isEqualTo(USER_ID);
            assertThat(ceremony.deviceId()).isEqualTo(DEVICE_ID);
            assertThat(ceremony.challenge()).isEqualTo(WebauthnTestData.challenge());

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().ceremonyId()).isEqualTo(ceremony.id());
            assertThat(result.requireData().options()).isSameAs(options);
            assertThat(result.requireData().expiresAt()).isEqualTo(NOW.plus(CEREMONY_TTL));
        }

        @Test
        void reusesTheExistingUserHandleAndExcludesTheExistingPasskeys() {
            List<WebauthnCredentialEntity> existing = List.of(WebauthnTestData.passkey(OTHER_PASSKEY_ID, USER_ID));
            givenUser(WebauthnTestData.userWithHandle(), existing);
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            service.execute(COMMAND);

            verify(challengeGenerator, times(1)).generate();
            verify(userRepository, never()).update(any());
            verify(optionsFactory).creation(aryEq(WebauthnTestData.challenge()), aryEq(WebauthnTestData.userHandle()),
                    eq(EMAIL), eq(DISPLAY_NAME), same(existing));
        }

        @Test
        void assignsAndPersistsAUserHandleOnTheFirstPasskey() {
            UserEntity user = givenUser(WebauthnTestData.user(), List.of());
            when(challengeGenerator.generate()).thenReturn(NEW_HANDLE, WebauthnTestData.challenge());
            when(userRepository.update(user)).thenReturn(user);
            stubOptions();

            service.execute(COMMAND);

            assertThat(user.getWebauthnUserHandle()).isEqualTo(NEW_HANDLE);
            assertThat(user.getUpdatedAt()).isEqualTo(NOW);
            verify(userRepository).update(same(user));
            verify(optionsFactory).creation(aryEq(WebauthnTestData.challenge()), aryEq(NEW_HANDLE),
                    anyString(), anyString(), anyList());
        }

        @Test
        void persistsTheHandleBeforeGeneratingTheChallengeAndStoringTheCeremony() {
            UserEntity user = givenUser(WebauthnTestData.user(), List.of());
            when(challengeGenerator.generate()).thenReturn(NEW_HANDLE, WebauthnTestData.challenge());
            when(userRepository.update(user)).thenReturn(user);
            stubOptions();

            service.execute(COMMAND);

            InOrder order = inOrder(userRepository, credentialRepository, challengeGenerator, ceremonyStore, optionsFactory);
            order.verify(userRepository).findByIdForUpdate(USER_ID);
            order.verify(credentialRepository).findAllActiveByUserId(USER_ID);
            order.verify(challengeGenerator).generate();
            order.verify(userRepository).update(user);
            order.verify(challengeGenerator).generate();
            order.verify(ceremonyStore).save(any(WebauthnCeremony.class), eq(CEREMONY_TTL));
            order.verify(optionsFactory).creation(any(), any(), anyString(), anyString(), anyList());
            verifyNoMoreInteractions(userRepository, credentialRepository, ceremonyStore, optionsFactory);
        }

        @Test
        void phoneOnlyUserIsNamedByThePhone() {
            UserEntity user = WebauthnTestData.phoneOnlyUser();
            user.assignWebauthnUserHandle(WebauthnTestData.userHandle(), NOW);
            givenUser(user, List.of());
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            service.execute(COMMAND);

            verify(optionsFactory).creation(any(), any(), eq(PHONE), eq(DISPLAY_NAME), anyList());
        }

        @Test
        void oneBelowTheLimitIsStillAllowed() {
            givenUser(WebauthnTestData.userWithHandle(), passkeys(MAX_PASSKEYS - 1));
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            assertThat(service.execute(COMMAND).isSuccess()).isTrue();
        }
    }

    @Nested
    class Rejections {

        @Test
        void missingUserIsUnauthorized() {
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.empty());

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(COMMAND);

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(result.getFirstError()).isEqualTo("User cannot register passkeys");
            verifyNoInteractions(credentialRepository, challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void userThatCannotLoginIsUnauthorized() {
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.deletedUser()));

            assertThat(service.execute(COMMAND).getStatus()).isEqualTo(401);
            verifyNoInteractions(credentialRepository, challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void reachingThePasskeyLimitIsAConflict() {
            givenUser(WebauthnTestData.userWithHandle(), passkeys(MAX_PASSKEYS));

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(COMMAND);

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Passkey limit of " + MAX_PASSKEYS + " reached");
            verifyNoInteractions(challengeGenerator, ceremonyStore, optionsFactory);
            verify(userRepository, never()).update(any());
        }

        @Test
        void invalidGeneratedHandleIsPropagatedWithoutStoringACeremony() {
            givenUser(WebauthnTestData.user(), List.of());
            when(challengeGenerator.generate()).thenReturn(new byte[0]);

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(COMMAND);

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors()).containsKey("webauthnUserHandle");
            verify(userRepository, never()).update(any());
            verifyNoInteractions(ceremonyStore, optionsFactory);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(clock, userRepository, credentialRepository, challengeGenerator, ceremonyStore);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = StartPasskeyRegistrationService.class
                    .getMethod("execute", StartPasskeyRegistrationCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
