package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RevokeAllPasskeysOfUserCommand;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;

@ExtendWith(MockitoExtension.class)
class RevokeAllPasskeysOfUserServiceTest {

    @Mock
    private WebauthnCredentialRepository repository;

    private RevokeAllPasskeysOfUserService service;

    @BeforeEach
    void setUp() {
        service = new RevokeAllPasskeysOfUserService(repository);
    }

    @ParameterizedTest
    @EnumSource(WebauthnRevokedReasonEnum.class)
    void revokesWithTheGivenReasonAndReturnsHowManyWereRevoked(WebauthnRevokedReasonEnum reason) {
        when(repository.revokeAllByUserId(USER_ID, reason)).thenReturn(3);

        Result<Integer> result = service.execute(new RevokeAllPasskeysOfUserCommand(USER_ID, reason));

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.requireData()).isEqualTo(3);
        verify(repository).revokeAllByUserId(USER_ID, reason);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void userWithoutPasskeysRevokesNothing() {
        when(repository.revokeAllByUserId(USER_ID, WebauthnRevokedReasonEnum.ACCOUNT_DELETED)).thenReturn(0);

        Result<Integer> result = service.execute(
                new RevokeAllPasskeysOfUserCommand(USER_ID, WebauthnRevokedReasonEnum.ACCOUNT_DELETED));

        assertThat(result.requireData()).isZero();
    }

    @Test
    void nullCommandIsRejected() {
        assertThatThrownBy(() -> service.execute(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("command");
        verifyNoInteractions(repository);
    }

    @Test
    void runsInAWriteTransaction() throws NoSuchMethodException {
        Method execute = RevokeAllPasskeysOfUserService.class.getMethod("execute", RevokeAllPasskeysOfUserCommand.class);

        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}
