package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.CEREMONY_TTL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DISPLAY_NAME;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EMAIL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PHONE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeySignUpCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony.SignUpProfile;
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

@ExtendWith(MockitoExtension.class)
class StartPasskeySignUpServiceTest {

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
    private StartPasskeySignUpService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new StartPasskeySignUpService(
                ceremonyStore, challengeGenerator, optionsFactory, WebauthnTestData.properties(), clock);
    }

    private static StartPasskeySignUpCommand command(String phone, String email) {
        return new StartPasskeySignUpCommand(Optional.ofNullable(phone), Optional.ofNullable(email), DISPLAY_NAME);
    }

    private void stubHappyPath() {
        when(challengeGenerator.generate()).thenReturn(WebauthnTestData.userHandle(), WebauthnTestData.challenge());
        when(optionsFactory.creation(any(), any(), anyString(), anyString(), anyList())).thenReturn(options);
    }

    @Nested
    class Success {

        @Test
        void storesASignUpCeremonyWithTheNormalizedProfile() {
            stubHappyPath();

            service.execute(command(null, "  Alice@YGGDRASIL.dev "));

            verify(ceremonyStore).save(ceremonyCaptor.capture(), eq(CEREMONY_TTL));
            WebauthnCeremony ceremony = ceremonyCaptor.getValue();
            SignUpProfile profile = ceremony.signUp();
            assertThat(ceremony.type()).isEqualTo(WebauthnCeremonyTypeEnum.SIGN_UP);
            assertThat(ceremony.challenge()).isEqualTo(WebauthnTestData.challenge());
            assertThat(ceremony.userId()).isNotNull();
            assertThat(ceremony.deviceId()).isNull();
            assertThat(profile).isNotNull();
            assertThat(profile.email()).isEqualTo(EMAIL);
            assertThat(profile.phone()).isNull();
            assertThat(profile.displayName()).isEqualTo(DISPLAY_NAME);
            assertThat(profile.userHandle()).isEqualTo(WebauthnTestData.userHandle());
        }

        @Test
        void returnsTheCeremonyIdTheOptionsAndTheExpiry() {
            stubHappyPath();

            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result =
                    service.execute(command(null, EMAIL));

            verify(ceremonyStore).save(ceremonyCaptor.capture(), eq(CEREMONY_TTL));
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().ceremonyId()).isEqualTo(ceremonyCaptor.getValue().id());
            assertThat(result.requireData().options()).isSameAs(options);
            assertThat(result.requireData().expiresAt()).isEqualTo(NOW.plus(CEREMONY_TTL));
        }

        @Test
        void buildsCreationOptionsWithoutExcludedCredentials() {
            stubHappyPath();

            service.execute(command(null, EMAIL));

            verify(optionsFactory).creation(
                    aryEq(WebauthnTestData.challenge()), aryEq(WebauthnTestData.userHandle()),
                    eq(EMAIL), eq(DISPLAY_NAME), eq(List.of()));
        }

        @Test
        void phoneOnlySignUpUsesThePhoneAsUserName() {
            stubHappyPath();

            service.execute(command(PHONE, null));

            verify(optionsFactory).creation(any(), any(), eq(PHONE), eq(DISPLAY_NAME), eq(List.of()));
        }

        @Test
        void generatesTheUserHandleBeforeTheChallengeAndStoresBeforeBuildingOptions() {
            stubHappyPath();

            service.execute(command(null, EMAIL));

            InOrder order = inOrder(clock, challengeGenerator, ceremonyStore, optionsFactory);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(challengeGenerator, times(2)).generate();
            order.verify(ceremonyStore).save(any(WebauthnCeremony.class), eq(CEREMONY_TTL));
            order.verify(optionsFactory).creation(any(), any(), anyString(), anyString(), anyList());
            verifyNoMoreInteractions(challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void everySignUpGetsAFreshUserIdAndCeremonyId() {
            when(challengeGenerator.generate()).thenReturn(
                    WebauthnTestData.userHandle(), WebauthnTestData.challenge(),
                    WebauthnTestData.userHandle(), WebauthnTestData.challenge());
            when(optionsFactory.creation(any(), any(), anyString(), anyString(), anyList())).thenReturn(options);

            service.execute(command(null, EMAIL));
            service.execute(command(null, EMAIL));

            verify(ceremonyStore, times(2)).save(ceremonyCaptor.capture(), eq(CEREMONY_TTL));
            List<WebauthnCeremony> ceremonies = ceremonyCaptor.getAllValues();
            assertThat(ceremonies.get(0).id()).isNotEqualTo(ceremonies.get(1).id());
            assertThat(ceremonies.get(0).userId()).isNotEqualTo(ceremonies.get(1).userId());
        }
    }

    @Nested
    class InvalidProfile {

        @Test
        void missingContactIsAValidationErrorAndNothingIsGeneratedOrStored() {
            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result = service.execute(command(null, null));

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors()).containsKey("contact");
            verifyNoInteractions(challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void invalidPhoneIsAValidationError() {
            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result =
                    service.execute(command("40028922", null));

            assertThat(result.getValidationErrors()).containsKey("phone");
            verifyNoInteractions(challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void blankDisplayNameIsAValidationError() {
            Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> result =
                    service.execute(new StartPasskeySignUpCommand(Optional.empty(), Optional.of(EMAIL), "   "));

            assertThat(result.getValidationErrors()).containsKey("displayName");
            verifyNoInteractions(challengeGenerator, ceremonyStore, optionsFactory);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedBeforeReadingTheClock() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(clock, challengeGenerator, ceremonyStore, optionsFactory);
        }

        @Test
        void doesNotOpenADatabaseTransaction() throws NoSuchMethodException {
            Method execute = StartPasskeySignUpService.class.getMethod("execute", StartPasskeySignUpCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}
