package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.ExistsUserRoleByCodesCommand;
import br.com.anderson.chat.modules.identity.port.in.usecases.userrole.ExistsUserRoleByCodesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ExistsUserRoleByCodesService implements ExistsUserRoleByCodesUseCase {

    private final UserRoleRepository userRoleRepository;

    @Override
    public @NonNull Result<Boolean> execute(ExistsUserRoleByCodesCommand command) {
        Result<String> parsed = UserRoleCode.parse(command.roleCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        return Result.ok(userRoleRepository.existsActive(command.userId(), parsed.requireData()));
    }
}