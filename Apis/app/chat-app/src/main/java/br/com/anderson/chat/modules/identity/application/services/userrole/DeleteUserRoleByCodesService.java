package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.DeleteUserRoleByCodesCommand;
import br.com.anderson.chat.modules.identity.port.in.usecases.userrole.DeleteUserRoleByCodesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeleteUserRoleByCodesService implements DeleteUserRoleByCodesUseCase {

    private final UserRoleRepository userRoleRepository;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(DeleteUserRoleByCodesCommand command) {
        Result<String> parsed = UserRoleCode.parse(command.roleCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        if (!userRoleRepository.revoke(command.userId(), parsed.requireData())) {
            return Result.notFound("User role not found");
        }

        return Result.ok();
    }
}