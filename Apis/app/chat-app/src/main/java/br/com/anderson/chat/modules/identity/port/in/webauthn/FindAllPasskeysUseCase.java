package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindAllPasskeysCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;

public interface FindAllPasskeysUseCase extends UseCase<FindAllPasskeysCommand, Page<PasskeyAdminDTO>> {
}