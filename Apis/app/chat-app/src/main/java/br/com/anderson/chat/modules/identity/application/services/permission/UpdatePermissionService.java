package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.UpdatePermissionCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.request.UpdatePermissionDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.UpdatePermissionUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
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
public class UpdatePermissionService implements UpdatePermissionUseCase {

    private final PermissionRepository permissionRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<PermissionEntity> execute(UpdatePermissionCommand command) {
        UpdatePermissionDTO dto = command.dto();

        Optional<PermissionEntity> found = permissionRepository.findByIdForUpdate(command.id());
        if (found.isEmpty()) {
            return Result.notFound("Permission not found");
        }

        PermissionEntity permission = found.get();
        if (permission.getVersion() != dto.version()) {
            return Result.conflict("Permission was modified by another request");
        }

        PermissionEntity.Details before = permission.currentDetails();

        Result<Void> changed = permission.updateDetails(dto.toDetails(), OffsetDateTime.now(clock));
        if (changed.isFailure()) {
            return Result.failure(changed);
        }

        if (permission.currentDetails().equals(before)) {
            return Result.ok(permission);
        }

        PermissionEntity updated = permissionRepository.update(permission);

        return Result.ok(updated);
    }
}