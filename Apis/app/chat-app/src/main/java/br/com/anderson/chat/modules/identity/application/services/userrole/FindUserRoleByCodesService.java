package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindUserRoleByCodesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.userrole.FindUserRoleByCodesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindUserRoleByCodesService implements FindUserRoleByCodesUseCase {

    private final UserRoleRepository userRoleRepository;

    @Override
    public @NonNull Result<UserRoleEntity> execute(FindUserRoleByCodesCommand command) {
        Result<String> parsed = UserRoleCode.parse(command.roleCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        return userRoleRepository.findActive(command.userId(), parsed.requireData())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("User role not found"));
    }
}