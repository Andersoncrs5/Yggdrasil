package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindAllUserRoleCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.userrole.FindAllUserRoleUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindAllUserRoleService implements FindAllUserRoleUseCase {

    private final UserRoleRepository userRoleRepository;

    @Override
    public @NonNull Result<Page<UserRoleEntity>> execute(FindAllUserRoleCommand command) {
        return userRoleRepository.search(command.dto());
    }
}