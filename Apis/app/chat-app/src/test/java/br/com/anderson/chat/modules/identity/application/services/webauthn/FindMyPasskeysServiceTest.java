package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindMyPasskeysCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.NewCredential;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindMyPasskeysServiceTest {

    private static final FindMyPasskeysCommand COMMAND = new FindMyPasskeysCommand(USER_ID, DEVICE_ID);

    @Mock
    private WebauthnCredentialRepository repository;

    private FindMyPasskeysService service;

    @BeforeEach
    void setUp() {
        service = new FindMyPasskeysService(repository);
    }

    private static WebauthnCredentialEntity registeredOn(UUID passkeyId, UUID deviceId) {
        NewCredential base = WebauthnTestData.newCredential(1L, true, true);
        NewCredential onDevice = new NewCredential(base.credentialId(), base.publicKeyCose(), base.signCount(),
                base.aaguid(), base.attestationFormat(), base.attestationObject(), base.attestationClientDataJson(),
                base.transports(), base.authenticatorAttachment(), base.discoverable(), deviceId,
                base.userVerified(), base.backupEligible(), base.backupState());
        return WebauthnTestData.passkey(passkeyId, USER_ID, onDevice);
    }

    @Test
    void mapsTheActivePasskeysInRepositoryOrderMarkingTheCurrentDevice() {
        when(repository.findAllActiveByUserId(USER_ID)).thenReturn(List.of(
                registeredOn(PASSKEY_ID, DEVICE_ID), registeredOn(OTHER_PASSKEY_ID, OTHER_DEVICE_ID)));

        Result<List<PasskeyDTO>> result = service.execute(COMMAND);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.requireData()).extracting(PasskeyDTO::id).containsExactly(PASSKEY_ID, OTHER_PASSKEY_ID);
        assertThat(result.requireData()).extracting(PasskeyDTO::registeredOnThisDevice).containsExactly(true, false);
        verify(repository).findAllActiveByUserId(USER_ID);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void userWithoutPasskeysGetsAnEmptyList() {
        when(repository.findAllActiveByUserId(USER_ID)).thenReturn(List.of());

        assertThat(service.execute(COMMAND).requireData()).isEmpty();
    }

    @Test
    void nullCommandIsRejected() {
        assertThatThrownBy(() -> service.execute(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("command");
        verifyNoInteractions(repository);
    }

    @Test
    void isReadOnly() throws NoSuchMethodException {
        Method execute = FindMyPasskeysService.class.getMethod("execute", FindMyPasskeysCommand.class);

        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
    }
}
