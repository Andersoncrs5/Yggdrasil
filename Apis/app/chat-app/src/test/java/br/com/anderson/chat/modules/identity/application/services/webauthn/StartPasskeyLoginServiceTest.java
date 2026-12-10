package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_TTL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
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

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeyLoginCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialRequestOptionsDTO;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

@ExtendWith(MockitoExtension.class)
class StartPasskeyLoginServiceTest {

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
    private PublicKeyCredentialRequestOptionsDTO options;
    @Captor
    private ArgumentCaptor<WebauthnCeremony> ceremonyCaptor;

    private Clock clock;
    private StartPasskeyLoginService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new StartPasskeyLoginService(userRepository, credentialRepository, ceremonyStore,
                challengeGenerator, optionsFactory, WebauthnTestData.properties(), clock);
    }

    private static StartPasskeyLoginCommand command(String identifier) {
        return new StartPasskeyLoginCommand(Optional.ofNullable(identifier));
    }

    private void stubCeremony() {
        when(challengeGenerator.generate()).thenReturn(WebauthnTestData.challenge());
        when(optionsFactory.request(any(), anyList())).thenReturn(options);
    }

    @Nested
    class DiscoverableLogin {

        @Test
        void withoutIdentifierStoresAnAuthenticationCeremonyAndAllowsAnyCredential() {
            stubCeremony();

            Result<PasskeyCeremonyDTO<PublicKeyCredentialRequestOptionsDTO>> result = service.execute(command(null));

            verify(ceremonyStore).save(ceremonyCaptor.capture(), eq(CEREMONY_TTL));
            WebauthnCeremony ceremony = ceremonyCaptor.getValue();
            assertThat(ceremony.type()).isEqualTo(WebauthnCeremonyTypeEnum.AUTHENTICATION);
            assertThat(ceremony.userId()).isNull();
            assertThat(ceremony.challenge()).isEqualTo(WebauthnTestData.challenge());
            verify(optionsFactory).request(aryEq(WebauthnTestData.challenge()), eq(List.of()));
            verifyNoInteractions(userRepository, credentialRepository);

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().ceremonyId()).isEqualTo(ceremony.id());
            assertThat(result.requireData().options()).isSameAs(options);
            assertThat(result.requireData().expiresAt()).isEqualTo(NOW.plus(CEREMONY_TTL));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "\t"})
        void blankIdentifierIsTreatedAsAbsent(String blank) {
            stubCeremony();

            service.execute(command(blank));

            verifyNoInteractions(userRepository, credentialRepository);
            verify(optionsFactory).request(any(), eq(List.of()));
        }
    }

    @Nested
    class IdentifiedLogin {

        @Test
        void emailIdentifierIsStrippedLowercasedAndRestrictsToTheUserPasskeys() {
            stubCeremony();
            List<WebauthnCredentialEntity> passkeys = List.of(WebauthnTestData.passkey());
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
            when(credentialRepository.findAllActiveByUserId(USER_ID)).thenReturn(passkeys);

            service.execute(command("  Alice@YGGDRASIL.dev  "));

            verify(optionsFactory).request(any(), same(passkeys));
            verify(userRepository, never()).findByPhone(anyString());
        }

        @Test
        void identifierWithoutAtSignIsLookedUpAsAPhone() {
            stubCeremony();
            when(userRepository.findByPhone(PHONE)).thenReturn(Optional.of(WebauthnTestData.phoneOnlyUser()));
            when(credentialRepository.findAllActiveByUserId(USER_ID)).thenReturn(List.of());

            service.execute(command(" " + PHONE + " "));

            verify(userRepository).findByPhone(PHONE);
            verify(userRepository, never()).findByEmail(anyString());
        }

        @Test
        void unknownUserStillStartsACeremonyWithAnEmptyAllowList() {
            stubCeremony();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

            Result<PasskeyCeremonyDTO<PublicKeyCredentialRequestOptionsDTO>> result = service.execute(command(EMAIL));

            assertThat(result.isSuccess()).isTrue();
            verify(optionsFactory).request(any(), eq(List.of()));
            verifyNoInteractions(credentialRepository);
        }

        @Test
        void userThatCannotLoginGetsAnEmptyAllowList() {
            stubCeremony();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(WebauthnTestData.deletedUser()));

            service.execute(command(EMAIL));

            verify(optionsFactory).request(any(), eq(List.of()));
            verifyNoInteractions(credentialRepository);
        }

        @Test
        void looksUpTheUserBeforeGeneratingAndStoringTheChallenge() {
            stubCeremony();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
            when(credentialRepository.findAllActiveByUserId(USER_ID)).thenReturn(List.of());

            service.execute(command(EMAIL));

            InOrder order = inOrder(userRepository, credentialRepository, challengeGenerator, ceremonyStore, optionsFactory);
            order.verify(userRepository).findByEmail(EMAIL);
            order.verify(credentialRepository).findAllActiveByUserId(USER_ID);
            order.verify(challengeGenerator).generate();
            order.verify(ceremonyStore).save(any(WebauthnCeremony.class), eq(CEREMONY_TTL));
            order.verify(optionsFactory).request(any(), anyList());
            verifyNoMoreInteractions(userRepository, credentialRepository, challengeGenerator, ceremonyStore, optionsFactory);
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
        void runsInAReadOnlyTransaction() throws NoSuchMethodException {
            Method execute = StartPasskeyLoginService.class.getMethod("execute", StartPasskeyLoginCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
        }
    }
}
