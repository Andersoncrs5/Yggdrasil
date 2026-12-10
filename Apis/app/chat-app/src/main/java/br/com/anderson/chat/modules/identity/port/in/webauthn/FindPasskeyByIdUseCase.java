package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindPasskeyByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindPasskeyByIdUseCase extends UseCase<FindPasskeyByIdCommand, PasskeyAdminDTO> {
}