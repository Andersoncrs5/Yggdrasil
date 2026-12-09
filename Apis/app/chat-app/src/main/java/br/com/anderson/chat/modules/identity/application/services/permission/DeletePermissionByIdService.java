package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.DeletePermissionByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.DeletePermissionByIdUseCase;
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
public class DeletePermissionByIdService implements DeletePermissionByIdUseCase {

    private final PermissionRepository permissionRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(DeletePermissionByIdCommand command) {
        Optional<PermissionEntity> found = permissionRepository.findByIdForUpdate(command.id());
        if (found.isEmpty()) {
            return Result.notFound("Permission not found");
        }

        PermissionEntity permission = found.get();
        if (permission.getVersion() != command.version()) {
            return Result.conflict("Permission was modified by another request");
        }

        Result<Void> deleted = permission.delete(OffsetDateTime.now(clock));
        if (deleted.isFailure()) {
            return deleted;
        }

        permissionRepository.update(permission);

        return Result.ok();
    }
}