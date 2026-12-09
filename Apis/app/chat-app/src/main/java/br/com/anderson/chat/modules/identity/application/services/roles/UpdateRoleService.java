package br.com.anderson.chat.modules.identity.application.services.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.UpdateRoleCommand;
import br.com.anderson.chat.modules.identity.application.dto.role.request.UpdateRoleDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.roles.UpdateRoleUseCase;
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
public class UpdateRoleService implements UpdateRoleUseCase {

    private final RoleRepository roleRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<RoleEntity> execute(UpdateRoleCommand command) {
        UpdateRoleDTO dto = command.dto();

        Optional<RoleEntity> found = roleRepository.findByIdForUpdate(command.id());
        if (found.isEmpty()) {
            return Result.notFound("Role not found");
        }

        RoleEntity role = found.get();
        if (role.getVersion() != dto.version()) {
            return Result.conflict("Role was modified by another request");
        }

        RoleEntity.Details before = role.currentDetails();

        Result<Void> changed = role.updateDetails(dto.toDetails(), OffsetDateTime.now(clock));
        if (changed.isFailure()) {
            return Result.failure(changed);
        }

        if (role.currentDetails().equals(before)) {
            return Result.ok(role);
        }

        RoleEntity updated = roleRepository.update(role);

        return Result.ok(updated);
    }
}