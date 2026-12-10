package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RemovePasskeyCommand;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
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

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RemovePasskeyServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private WebauthnCredentialRepository credentialRepository;

    private Clock clock;
    private RemovePasskeyService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new RemovePasskeyService(userRepository, credentialRepository, clock);
    }

    private static RemovePasskeyCommand command(long version) {
        return new RemovePasskeyCommand(USER_ID, PASSKEY_ID, version);
    }

    private WebauthnCredentialEntity givenLockedPasskey(WebauthnCredentialEntity passkey) {
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
        when(credentialRepository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.of(passkey));
        return passkey;
    }

    @Nested
    class Success {

        @Test
        void softDeletesThePasskeyAsRemovedByTheUser() {
            WebauthnCredentialEntity passkey = givenLockedPasskey(WebauthnTestData.passkey());
            when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn(2L);
            when(credentialRepository.update(passkey)).thenReturn(passkey);

            Result<Void> result = service.execute(command(passkey.getVersion()));

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData()).isNull();
            assertThat(passkey.isActive()).isFalse();
            assertThat(passkey.getDeletedAt()).isEqualTo(NOW);
            assertThat(passkey.getRevokedReason()).isEqualTo(WebauthnRevokedReasonEnum.USER_REMOVED);
            verify(credentialRepository).update(same(passkey));
        }

        @Test
        void locksTheUserThenThePasskeyThenCountsAndUpdates() {
            WebauthnCredentialEntity passkey = givenLockedPasskey(WebauthnTestData.passkey());
            when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn(2L);
            when(credentialRepository.update(passkey)).thenReturn(passkey);

            service.execute(command(passkey.getVersion()));

            InOrder order = inOrder(userRepository, credentialRepository, clock);
            order.verify(userRepository).findByIdForUpdate(USER_ID);
            order.verify(credentialRepository).findByIdForUpdate(PASSKEY_ID);
            order.verify(credentialRepository).countActiveByUserId(USER_ID);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(credentialRepository).update(passkey);
            verifyNoMoreInteractions(userRepository, credentialRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void missingUserIsReportedAsAMissingPasskey() {
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.empty());

            Result<Void> result = service.execute(command(0));

            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Passkey not found");
            verifyNoInteractions(credentialRepository);
        }

        @Test
        void missingPasskey() {
            when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(WebauthnTestData.userWithHandle()));
            when(credentialRepository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.empty());

            assertThat(service.execute(command(0)).getStatus()).isEqualTo(404);
            verify(credentialRepository, never()).update(any());
        }

        @Test
        void passkeyOfAnotherUserIsUntouched() {
            WebauthnCredentialEntity foreign = givenLockedPasskey(WebauthnTestData.passkey(PASSKEY_ID, OTHER_USER_ID));

            assertThat(service.execute(command(foreign.getVersion())).getStatus()).isEqualTo(404);
            assertThat(foreign.isActive()).isTrue();
            verify(credentialRepository, never()).countActiveByUserId(any());
            verify(credentialRepository, never()).update(any());
        }

        @Test
        void alreadyRemovedPasskey() {
            givenLockedPasskey(WebauthnTestData.removedPasskey());

            assertThat(service.execute(command(0)).getStatus()).isEqualTo(404);
            verify(credentialRepository, never()).update(any());
        }
    }

    @Nested
    class Conflicts {

        @Test
        void staleVersionIsAConflictAndNothingChanges() {
            WebauthnCredentialEntity passkey = givenLockedPasskey(WebauthnTestData.passkey());

            Result<Void> result = service.execute(command(passkey.getVersion() + 1));

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Passkey was modified by another request");
            assertThat(passkey.isActive()).isTrue();
            verify(credentialRepository, never()).countActiveByUserId(any());
            verify(credentialRepository, never()).update(any());
            verifyNoInteractions(clock);
        }

        @Test
        void lastPasskeyOfTheAccountCannotBeRemoved() {
            WebauthnCredentialEntity passkey = givenLockedPasskey(WebauthnTestData.passkey());
            when(credentialRepository.countActiveByUserId(USER_ID)).thenReturn((long) RemovePasskeyService.MINIMUM_PASSKEYS);

            Result<Void> result = service.execute(command(passkey.getVersion()));

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Cannot remove the last passkey of the account");
            assertThat(passkey.isActive()).isTrue();
            verify(credentialRepository, never()).update(any());
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(userRepository, credentialRepository, clock);
        }

        @Test
        void runsInAWriteTransaction() throws NoSuchMethodException {
            Method execute = RemovePasskeyService.class.getMethod("execute", RemovePasskeyCommand.class);

            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
