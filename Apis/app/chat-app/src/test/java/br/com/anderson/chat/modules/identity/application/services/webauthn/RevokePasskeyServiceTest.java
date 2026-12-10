package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EARLIER;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.FIXED_INSTANT;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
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

import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.RevokePasskeyCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RevokePasskeyServiceTest {

    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private Clock clock;
    private RevokePasskeyService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new RevokePasskeyService(credentialRepository, refreshTokenRepository, clock);
    }

    private static RevokePasskeyCommand command(WebauthnRevokedReasonEnum reason) {
        return new RevokePasskeyCommand(PASSKEY_ID, reason);
    }

    private WebauthnCredentialEntity givenActive() {
        WebauthnCredentialEntity passkey = WebauthnTestData.passkey();
        when(credentialRepository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.of(passkey));
        when(credentialRepository.update(passkey)).thenReturn(passkey);
        return passkey;
    }

    @Nested
    class ActivePasskey {

        @Test
        void softDeletesWithTheGivenReasonAndReturnsTheAdminView() {
            WebauthnCredentialEntity passkey = givenActive();

            Result<PasskeyAdminDTO> result = service.execute(command(WebauthnRevokedReasonEnum.ADMIN));

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(passkey.isActive()).isFalse();
            assertThat(passkey.getDeletedAt()).isEqualTo(NOW);
            assertThat(passkey.getRevokedReason()).isEqualTo(WebauthnRevokedReasonEnum.ADMIN);
            assertThat(result.requireData()).isEqualTo(PasskeyAdminDTO.from(passkey));
            verify(credentialRepository).update(same(passkey));
        }

        @ParameterizedTest
        @EnumSource(value = WebauthnRevokedReasonEnum.class, names = "COMPROMISED", mode = EnumSource.Mode.EXCLUDE)
        void ordinaryRevocationKeepsTheSessionsAlive(WebauthnRevokedReasonEnum reason) {
            givenActive();

            service.execute(command(reason));

            verifyNoInteractions(refreshTokenRepository);
        }

        @Test
        void compromisedPasskeyAlsoRevokesEverySessionOfTheOwner() {
            givenActive();
            when(refreshTokenRepository.revokeAllByUserId(USER_ID, RefreshTokenRevokedReasonEnum.ADMIN)).thenReturn(4);

            Result<PasskeyAdminDTO> result = service.execute(command(WebauthnRevokedReasonEnum.COMPROMISED));

            assertThat(result.requireData().revokedReason()).isEqualTo(WebauthnRevokedReasonEnum.COMPROMISED);
            verify(refreshTokenRepository).revokeAllByUserId(USER_ID, RefreshTokenRevokedReasonEnum.ADMIN);
            verifyNoMoreInteractions(refreshTokenRepository);
        }

        @Test
        void persistsThePasskeyBeforeRevokingTheSessions() {
            WebauthnCredentialEntity passkey = givenActive();
            when(refreshTokenRepository.revokeAllByUserId(USER_ID, RefreshTokenRevokedReasonEnum.ADMIN)).thenReturn(1);

            service.execute(command(WebauthnRevokedReasonEnum.COMPROMISED));

            InOrder order = inOrder(credentialRepository, clock, refreshTokenRepository);
            order.verify(credentialRepository).findByIdForUpdate(PASSKEY_ID);
            order.verify(clock).instant();
            order.verify(credentialRepository).update(passkey);
            order.verify(refreshTokenRepository).revokeAllByUserId(USER_ID, RefreshTokenRevokedReasonEnum.ADMIN);
            verifyNoMoreInteractions(credentialRepository);
        }
    }

    @Nested
    class AlreadyRevokedOrMissing {

        @Test
        void alreadyRevokedPasskeyIsReturnedAsIsWithoutWriting() {
            WebauthnCredentialEntity removed = WebauthnTestData.removedPasskey();
            when(credentialRepository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.empty());
            when(credentialRepository.findByIdWithDeleted(PASSKEY_ID)).thenReturn(Optional.of(removed));

            Result<PasskeyAdminDTO> result = service.execute(command(WebauthnRevokedReasonEnum.COMPROMISED));

            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData().deletedAt()).isEqualTo(EARLIER);
            assertThat(result.requireData().revokedReason()).isEqualTo(WebauthnRevokedReasonEnum.USER_REMOVED);
            verify(credentialRepository, never()).update(any());
            verifyNoInteractions(refreshTokenRepository, clock);
        }

        @Test
        void missingPasskeyIsNotFound() {
            when(credentialRepository.findByIdForUpdate(PASSKEY_ID)).thenReturn(Optional.empty());
            when(credentialRepository.findByIdWithDeleted(PASSKEY_ID)).thenReturn(Optional.empty());

            Result<PasskeyAdminDTO> result = service.execute(command(WebauthnRevokedReasonEnum.ADMIN));

            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Passkey not found");
            verifyNoInteractions(refreshTokenRepository);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("command");
            verifyNoInteractions(credentialRepository, refreshTokenRepository, clock);
        }

        @Test
        void requiresTheRevokePermissionAndAWriteTransaction() throws NoSuchMethodException {
            Method execute = RevokePasskeyService.class.getMethod("execute", RevokePasskeyCommand.class);

            assertThat(execute.getAnnotation(PermissionAllowed.class).value()).containsExactly("passkey:revoke");
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}
