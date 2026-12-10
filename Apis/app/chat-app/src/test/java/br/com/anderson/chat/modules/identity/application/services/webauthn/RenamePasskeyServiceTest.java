package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EARLIER;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.LABEL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RenamePasskeyCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RenamePasskeyServiceTest {

    @Mock
    private WebauthnCredentialRepository repository;

    private Clock clock;
    private RenamePasskeyService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new RenamePasskeyService(repository, clock);
    }

    private static RenamePasskeyCommand command(long version, String label) {
        return new RenamePasskeyCommand(USER_ID, DEVICE_ID, PASSKEY_ID, version, Optional.ofNullable(label));
    }

    private WebauthnCredentialEntity givenLocked(WebauthnCredentialEntity passkey) {
        when(repository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.of(passkey));
        return passkey;
    }

    @Nested
    class Success {

        @Test
        void renamesTouchesAndPersistsTheLockedInstance() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());
            when(repository.update(passkey)).thenReturn(passkey);

            Result<PasskeyDTO> result = service.execute(command(passkey.getVersion(), "  YubiKey  "));

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().label()).isEqualTo("YubiKey");
            assertThat(result.requireData().registeredOnThisDevice()).isTrue();
            assertThat(passkey.getLabel()).isEqualTo("YubiKey");
            assertThat(passkey.getUpdatedAt()).isEqualTo(NOW);
            verify(repository).update(same(passkey));
        }

        @Test
        void returnsWhatTheRepositoryPersisted() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());
            WebauthnCredentialEntity persisted = WebauthnTestData.passkey();
            persisted.incrementVersion();
            when(repository.update(passkey)).thenReturn(persisted);

            Result<PasskeyDTO> result = service.execute(command(passkey.getVersion(), "YubiKey"));

            assertThat(result.requireData().version()).isEqualTo(persisted.getVersion());
        }

        @Test
        void absentOrBlankLabelClearsIt() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());
            when(repository.update(passkey)).thenReturn(passkey);

            Result<PasskeyDTO> result = service.execute(command(passkey.getVersion(), null));

            assertThat(result.requireData().label()).isNull();
            assertThat(passkey.getLabel()).isNull();
        }

        @Test
        void sameLabelIsANoOpWithoutWriting() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());

            Result<PasskeyDTO> result = service.execute(command(passkey.getVersion(), " " + LABEL + " "));

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().label()).isEqualTo(LABEL);
            assertThat(passkey.getUpdatedAt()).isEqualTo(EARLIER);
            verify(repository, never()).update(any());
        }

        @Test
        void locksThenReadsTheClockThenUpdates() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());
            when(repository.update(passkey)).thenReturn(passkey);

            service.execute(command(passkey.getVersion(), "YubiKey"));

            InOrder order = inOrder(repository, clock);
            order.verify(repository).findByIdForUpdate(PASSKEY_ID);
            order.verify(clock).instant();
            order.verify(repository).update(passkey);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class Rejections {

        @Test
        void missingPasskeyIsNotFound() {
            when(repository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.empty());

            Result<PasskeyDTO> result = service.execute(command(0, "YubiKey"));

            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Passkey not found");
        }

        @Test
        void passkeyOfAnotherUserIsNotFoundAndUntouched() {
            WebauthnCredentialEntity foreign = givenLocked(WebauthnTestData.passkey(PASSKEY_ID, OTHER_USER_ID));

            assertThat(service.execute(command(foreign.getVersion(), "Mine now")).getStatus()).isEqualTo(404);
            assertThat(foreign.getLabel()).isEqualTo(LABEL);
            verify(repository, never()).update(any());
        }

        @Test
        void removedPasskeyIsNotFound() {
            givenLocked(WebauthnTestData.removedPasskey());

            assertThat(service.execute(command(0, "YubiKey")).getStatus()).isEqualTo(404);
            verify(repository, never()).update(any());
        }

        @Test
        void staleVersionIsAConflictBeforeReadingTheClock() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());

            Result<PasskeyDTO> result = service.execute(command(passkey.getVersion() + 1, "YubiKey"));

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Passkey was modified by another request");
            assertThat(passkey.getLabel()).isEqualTo(LABEL);
            verify(repository, never()).update(any());
            verifyNoInteractions(clock);
        }

        @Test
        void labelTooLongIsAValidationErrorAndNothingIsWritten() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());

            Result<PasskeyDTO> result = service.execute(
                    command(passkey.getVersion(), "x".repeat(WebauthnCredentialEntity.LABEL_MAX_LENGTH + 1)));

            assertThat(result.getValidationErrors()).containsKey("label");
            assertThat(passkey.getLabel()).isEqualTo(LABEL);
            verify(repository, never()).update(any());
        }

        @Test
        void optimisticLockFailurePropagatesUnchanged() {
            WebauthnCredentialEntity passkey = givenLocked(WebauthnTestData.passkey());
            OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
            when(repository.update(passkey)).thenThrow(stale);

            assertThatThrownBy(() -> service.execute(command(passkey.getVersion(), "YubiKey"))).isSameAs(stale);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(repository, clock);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = RenamePasskeyService.class.getMethod("execute", RenamePasskeyCommand.class);

            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
