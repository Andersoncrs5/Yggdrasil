package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindAllPasskeysCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.filter.WebauthnCredentialFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class FindAllPasskeysServiceTest {

    @Mock
    private WebauthnCredentialRepository repository;

    private FindAllPasskeysService service;
    private WebauthnCredentialFilterDTO filter;

    @BeforeEach
    void setUp() {
        service = new FindAllPasskeysService(repository);
        filter = WebauthnCredentialFilterDTO.builder().userId(USER_ID).build();
    }

    @Test
    void mapsEveryCredentialToTheAdminViewKeepingThePageMetadata() {
        WebauthnCredentialEntity first = WebauthnTestData.passkey();
        WebauthnCredentialEntity second = WebauthnTestData.removedPasskey();
        Page<WebauthnCredentialEntity> page = Page.of(List.of(first, second), 12, 1, 2);
        when(repository.search(same(filter))).thenReturn(Result.ok(page));

        Result<Page<PasskeyAdminDTO>> result = service.execute(new FindAllPasskeysCommand(filter));

        assertThat(result.getStatus()).isEqualTo(200);
        Page<PasskeyAdminDTO> mapped = result.requireData();
        assertThat(mapped.content()).containsExactly(PasskeyAdminDTO.from(first), PasskeyAdminDTO.from(second));
        assertThat(mapped.page()).isEqualTo(page.page());
        assertThat(mapped.content().get(1).revokedReason()).isNotNull();
        verify(repository).search(same(filter));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void emptyPageStaysEmpty() {
        when(repository.search(same(filter))).thenReturn(Result.ok(Page.empty(0, 20)));

        Result<Page<PasskeyAdminDTO>> result = service.execute(new FindAllPasskeysCommand(filter));

        assertThat(result.requireData().content()).isEmpty();
        assertThat(result.requireData().hasContent()).isFalse();
    }

    @Test
    void searchFailureIsPropagated() {
        when(repository.search(same(filter))).thenReturn(Result.badRequest("Invalid sort field"));

        Result<Page<PasskeyAdminDTO>> result = service.execute(new FindAllPasskeysCommand(filter));

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getFirstError()).isEqualTo("Invalid sort field");
    }

    @Test
    void adminViewExposesIdsOfEveryCredential() {
        Page<WebauthnCredentialEntity> page = Page.of(
                List.of(WebauthnTestData.passkey(), WebauthnTestData.passkey(OTHER_PASSKEY_ID, USER_ID)), 2, 0, 20);
        when(repository.search(same(filter))).thenReturn(Result.ok(page));

        Result<Page<PasskeyAdminDTO>> result = service.execute(new FindAllPasskeysCommand(filter));

        assertThat(result.requireData().content()).extracting(PasskeyAdminDTO::id)
                .containsExactly(PASSKEY_ID, OTHER_PASSKEY_ID);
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
        Method execute = FindAllPasskeysService.class.getMethod("execute", FindAllPasskeysCommand.class);

        assertThat(execute.getAnnotation(PermissionAllowed.class).value()).containsExactly("passkey:read:any");
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
    }
}
