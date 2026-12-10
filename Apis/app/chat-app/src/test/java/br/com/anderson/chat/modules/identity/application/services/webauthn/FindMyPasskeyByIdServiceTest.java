package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.LABEL;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.PASSKEY_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindMyPasskeyByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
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
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindMyPasskeyByIdServiceTest {

    @Mock
    private WebauthnCredentialRepository repository;

    private FindMyPasskeyByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindMyPasskeyByIdService(repository);
    }

    private static FindMyPasskeyByIdCommand command(UUID currentDevice) {
        return new FindMyPasskeyByIdCommand(USER_ID, currentDevice, PASSKEY_ID);
    }

    @Test
    void returnsTheOwnersViewMarkingTheCurrentDevice() {
        when(repository.findById(PASSKEY_ID)).thenReturn(Optional.of(WebauthnTestData.passkey()));

        Result<PasskeyDTO> result = service.execute(command(DEVICE_ID));

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.requireData().id()).isEqualTo(PASSKEY_ID);
        assertThat(result.requireData().label()).isEqualTo(LABEL);
        assertThat(result.requireData().registeredOnThisDevice()).isTrue();
        verify(repository).findById(PASSKEY_ID);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void passkeyRegisteredElsewhereIsNotMarkedAsThisDevice() {
        when(repository.findById(PASSKEY_ID)).thenReturn(Optional.of(WebauthnTestData.passkey()));

        assertThat(service.execute(command(OTHER_DEVICE_ID)).requireData().registeredOnThisDevice()).isFalse();
    }

    @Test
    void passkeyOfAnotherUserIsHiddenAsNotFound() {
        when(repository.findById(PASSKEY_ID))
                .thenReturn(Optional.of(WebauthnTestData.passkey(PASSKEY_ID, OTHER_USER_ID)));

        Result<PasskeyDTO> result = service.execute(command(DEVICE_ID));

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("Passkey not found");
    }

    @Test
    void removedPasskeyIsNotFound() {
        when(repository.findById(PASSKEY_ID)).thenReturn(Optional.of(WebauthnTestData.removedPasskey()));

        assertThat(service.execute(command(DEVICE_ID)).getStatus()).isEqualTo(404);
    }

    @Test
    void missingPasskeyIsNotFound() {
        when(repository.findById(PASSKEY_ID)).thenReturn(Optional.empty());

        assertThat(service.execute(command(DEVICE_ID)).getStatus()).isEqualTo(404);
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
        Method execute = FindMyPasskeyByIdService.class.getMethod("execute", FindMyPasskeyByIdCommand.class);

        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
    }
}
