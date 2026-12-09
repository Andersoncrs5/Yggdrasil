package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindPermissionByCodeCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.FindPermissionByCodeUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FindPermissionByCodeService implements FindPermissionByCodeUseCase {

    private final PermissionRepository permissionRepository;

    @Override
    public @NonNull Result<PermissionEntity> execute(FindPermissionByCodeCommand command) {
        String code = command.code().strip().toLowerCase(Locale.ROOT);

        if (code.isEmpty()) {
            return Result.validation(Map.of("code", List.of("is required")));
        }
        if (!PermissionEntity.CODE_PATTERN.matcher(code).matches()) {
            return Result.validation(Map.of("code", List.of(PermissionValidationRules.CODE_MESSAGE)));
        }

        return permissionRepository.findByCode(code)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Permission not found"));
    }
}