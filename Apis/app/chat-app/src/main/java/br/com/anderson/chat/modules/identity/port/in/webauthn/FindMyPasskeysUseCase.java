package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindMyPasskeysCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

import java.util.List;

public interface FindMyPasskeysUseCase extends UseCase<FindMyPasskeysCommand, List<PasskeyDTO>> {
}