package br.com.anderson.chat.modules.identity.application.services.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.FindRoleByCodeCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.roles.FindRoleByCodeUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FindRoleByCodeService implements FindRoleByCodeUseCase {

    private final RoleRepository roleRepository;

    @Override
    public @NonNull Result<RoleEntity> execute(FindRoleByCodeCommand command) {
        String code = command.code().strip().toUpperCase(Locale.ROOT);

        if (code.isEmpty()) {
            return Result.validation(Map.of("code", List.of("is required")));
        }
        if (!RoleEntity.CODE_PATTERN.matcher(code).matches()) {
            return Result.validation(Map.of("code",
                    List.of("must have 2 to 32 characters: uppercase letters or underscore, starting with a letter")));
        }

        return roleRepository.findByCode(code)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Role not found"));
    }
}