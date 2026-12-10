package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_TTL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DISPLAY_NAME;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.MAX_PASSKEYS;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeyEnrollmentCommand;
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
class StartPasskeyEnrollmentServiceTest {

    private static final String CODE = USER_ID + ".s3cr3t";
    private static final byte[] NEW_HANDLE = WebauthnTestData.bytes(32, 21);

    @Mock
    private PasskeyEnrollmentCodes enrollmentCodes;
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
    private StartPasskeyEnrollmentService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new StartPasskeyEnrollmentService(enrollmentCodes, userRepository, credentialRepository,
                ceremonyStore, challengeGenerator, optionsFactory, WebauthnTestData.properties(), clock);
    }

    private static StartPasskeyEnrollmentCommand command(String code) {
        return new StartPasskeyEnrollmentCommand(code);
    }

    private UserEntity givenRedeemedUser(UserEntity user, List<WebauthnCredentialEntity> existing) {
        when(enrollmentCodes.redeem(CODE)).thenReturn(Optional.of(USER_ID));
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(credentialRepository.findAllActiveByUserId(USER_ID)).thenReturn(existing);
        return user;
    }

    private void stubOptions() {
        when(optionsFactory.creation(any(), any(), anyString(), anyString(), anyList())).thenReturn(options);
    }

    @Nested
    class Success {

        @Test
        void storesAnEnrollmentCeremonyForTheUserOfTheCode() {
            givenRedeemedUser(WebauthnTestData.userWithHandle(), List.of());
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(command(CODE));

            verify(ceremonyStore).save(ceremonyCaptor.capture(), eq(CEREMONY_TTL));
            WebauthnCeremony ceremony = ceremonyCaptor.getValue();
            assertThat(ceremony.type()).isEqualTo(WebauthnCeremonyTypeEnum.ENROLLMENT);
            assertThat(ceremony.userId()).isEqualTo(USER_ID);
            assertThat(ceremony.deviceId()).isNull();
            assertThat(ceremony.challenge()).isEqualTo(WebauthnTestData.challenge());

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().ceremonyId()).isEqualTo(ceremony.id());
            assertThat(result.requireData().options()).isSameAs(options);
            assertThat(result.requireData().expiresAt()).isEqualTo(NOW.plus(CEREMONY_TTL));
        }

        @Test
        void stripsTheCodeBeforeRedeemingIt() {
            givenRedeemedUser(WebauthnTestData.userWithHandle(), List.of());
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            service.execute(command("  " + CODE + "\n"));

            verify(enrollmentCodes).redeem(CODE);
        }

        @Test
        void excludesExistingPasskeysAndReusesTheHandle() {
            List<WebauthnCredentialEntity> existing = List.of(WebauthnTestData.passkey());
            givenRedeemedUser(WebauthnTestData.userWithHandle(), existing);
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            service.execute(command(CODE));

            verify(optionsFactory).creation(aryEq(WebauthnTestData.challenge()), aryEq(WebauthnTestData.userHandle()),
                    eq(EMAIL), eq(DISPLAY_NAME), same(existing));
            verify(userRepository, never()).update(any());
        }

        @Test
        void assignsAHandleWhenTheUserHasNone() {
            UserEntity user = givenRedeemedUser(WebauthnTestData.user(), List.of());
            when(challengeGenerator.generate()).thenReturn(NEW_HANDLE, WebauthnTestData.challenge());
            when(userRepository.update(user)).thenReturn(user);
            stubOptions();

            service.execute(command(CODE));

            assertThat(user.getWebauthnUserHandle()).isEqualTo(NEW_HANDLE);
            verify(userRepository).update(same(user));
        }

        @Test
        void phoneOnlyUserIsNamedByThePhoneLikeInRegistration() {
            UserEntity user = WebauthnTestData.phoneOnlyUser();
            user.assignWebauthnUserHandle(WebauthnTestData.userHandle(), NOW);
            givenRedeemedUser(user, List.of());
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            service.execute(command(CODE));

            verify(optionsFactory).creation(any(), any(), eq(PHONE), eq(DISPLAY_NAME), anyList());
        }

        @Test
        void redeemsTheCodeBeforeLockingTheUser() {
            givenRedeemedUser(WebauthnTestData.userWithHandle(), List.of());
            when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
            stubOptions();

            service.execute(command(CODE));

            InOrder order = inOrder(enrollmentCodes, userRepository, credentialRepository, challengeGenerator,
                    ceremonyStore, optionsFactory);
            order.verify(enrollmentCodes).redeem(CODE);
            order.verify(userRepository).findByIdForUpdate(USER_ID);
            order.verify(credentialRepository).findAllActiveByUserId(USER_ID);
            order.verify(challengeGenerator).generate();
            order.verify(ceremonyStore).save(any(WebauthnCeremony.class), eq(CEREMONY_TTL));
            order.verify(optionsFactory).creation(any(), any(), anyString(), anyString(), anyList());
            verifyNoMoreInteractions(enrollmentCodes, userRepository, credentialRepository, ceremonyStore);
        }
    }

    @Nested
    class Rejections {

        @Test
        void invalidOrExpiredCodeIsUnauthorizedAndTouchesNothingElse() {
            when(enrollmentCodes.redeem(CODE)).thenReturn(Optional.empty());

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(command(CODE));

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(result.getFirstError()).isEqualTo(StartPasskeyEnrollmentService.INVALID_CODE);
            verifyNoInteractions(userRepository, credentialRepository, challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void missingUserLooksExactlyLikeAnInvalidCode() {
            when(enrollmentCodes.redeem(CODE)).thenReturn(Optional.of(USER_ID));
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.empty());

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(command(CODE));

            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(result.getFirstError()).isEqualTo(StartPasskeyEnrollmentService.INVALID_CODE);
            verifyNoInteractions(credentialRepository, ceremonyStore);
        }

        @Test
        void userThatCannotLoginLooksExactlyLikeAnInvalidCode() {
            when(enrollmentCodes.redeem(CODE)).thenReturn(Optional.of(USER_ID));
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.deletedUser()));

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(command(CODE));

            assertThat(result.getFirstError()).isEqualTo(StartPasskeyEnrollmentService.INVALID_CODE);
            verifyNoInteractions(credentialRepository, ceremonyStore);
        }

        @Test
        void reachingThePasskeyLimitIsAConflict() {
            List<WebauthnCredentialEntity> full = IntStream.range(0, MAX_PASSKEYS)
                    .mapToObj(i -> WebauthnTestData.passkey(UUID.randomUUID(), USER_ID)).toList();
            givenRedeemedUser(WebauthnTestData.userWithHandle(), full);

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(command(CODE));

            assertThat(result.getStatus()).isEqualTo(409);
            verifyNoInteractions(challengeGenerator, ceremonyStore, optionsFactory);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(clock, enrollmentCodes, userRepository, ceremonyStore);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = StartPasskeyEnrollmentService.class.getMethod("execute", StartPasskeyEnrollmentCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
