package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EARLIER;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindPasskeyByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class FindPasskeyByIdServiceTest {

    private static final FindPasskeyByIdCommand COMMAND = new FindPasskeyByIdCommand(PASSKEY_ID);

    @Mock
    private WebauthnCredentialRepository repository;

    private FindPasskeyByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindPasskeyByIdService(repository);
    }

    @Test
    void returnsTheAdminViewOfAnActivePasskey() {
        WebauthnCredentialEntity passkey = WebauthnTestData.passkey();
        when(repository.findByIdWithDeleted(PASSKEY_ID)).thenReturn(Optional.of(passkey));

        Result<PasskeyAdminDTO> result = service.execute(COMMAND);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.requireData()).isEqualTo(PasskeyAdminDTO.from(passkey));
        verify(repository).findByIdWithDeleted(PASSKEY_ID);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void alsoReturnsRevokedPasskeysForAuditing() {
        when(repository.findByIdWithDeleted(PASSKEY_ID)).thenReturn(Optional.of(WebauthnTestData.removedPasskey()));

        PasskeyAdminDTO view = service.execute(COMMAND).requireData();

        assertThat(view.deletedAt()).isEqualTo(EARLIER);
        assertThat(view.revokedReason()).isEqualTo(WebauthnRevokedReasonEnum.USER_REMOVED);
    }

    @Test
    void missingPasskeyIsNotFound() {
        when(repository.findByIdWithDeleted(PASSKEY_ID)).thenReturn(Optional.empty());

        Result<PasskeyAdminDTO> result = service.execute(COMMAND);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("Passkey not found");
    }

    @Test
    void nullCommandIsRejected() {
        assertThatThrownBy(() -> service.execute(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("command");
        verifyNoInteractions(repository);
    }

    @Test
    void requiresTheReadAnyPermissionAndIsReadOnly() throws NoSuchMethodException {
        Method execute = FindPasskeyByIdService.class.getMethod("execute", FindPasskeyByIdCommand.class);

        assertThat(execute.getAnnotation(PermissionAllowed.class).value()).containsExactly("passkey:read:any");
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
    }
}
