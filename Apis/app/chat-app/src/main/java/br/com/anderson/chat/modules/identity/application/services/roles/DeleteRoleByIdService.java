package br.com.anderson.chat.modules.identity.application.services.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.DeleteRoleByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.roles.DeleteRoleByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DeleteRoleByIdService implements DeleteRoleByIdUseCase {

    private final RoleRepository roleRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(DeleteRoleByIdCommand command) {
        Optional<RoleEntity> found = roleRepository.findByIdForUpdate(command.id());
        if (found.isEmpty()) {
            return Result.notFound("Role not found");
        }

        RoleEntity role = found.get();
        if (role.getVersion() != command.version()) {
            return Result.conflict("Role was modified by another request");
        }

        Result<Void> deleted = role.delete(OffsetDateTime.now(clock));
        if (deleted.isFailure()) {
            return deleted;
        }

        roleRepository.update(role);

        return Result.ok();
    }
}