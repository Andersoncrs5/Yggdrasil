package br.com.anderson.chat.modules.identity.port.in.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeyEnrollmentCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface StartPasskeyEnrollmentUseCase
        extends UseCase<StartPasskeyEnrollmentCommand, PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> {
}