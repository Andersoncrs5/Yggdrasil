package br.com.anderson.chat.modules.identity.application.bootstrap;

import br.com.anderson.chat.modules.identity.application.commands.bootstrap.EnsureSuperAdminCommand;
import br.com.anderson.chat.modules.identity.application.services.webauthn.PasskeyEnrollmentCodes;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.in.bootstrap.EnsureSuperAdminBootstrap;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnsureSuperAdminBootstrapService implements EnsureSuperAdminBootstrap {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final PasskeyEnrollmentCodes enrollmentCodes;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<UUID> bootstrap(EnsureSuperAdminCommand command) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        String email = command.email().strip().toLowerCase(Locale.ROOT);

        Optional<RoleEntity> role = roleRepository.findByCode(SUPER_ADMIN);
        if (role.isEmpty()) {
            return Result.notFound("Role " + SUPER_ADMIN + " not found; check the RBAC seed");
        }

        Result<UserEntity> user = userRepository.findByEmail(email)
                .map(Result::ok)
                .orElseGet(() -> register(email, command, now));
        if (user.isFailure()) {
            return Result.failure(user);
        }
        UserEntity superAdmin = user.requireData();

        if (!superAdmin.canLogin()) {
            return Result.conflict("Super admin user " + superAdmin.getId() + " cannot login");
        }

        if (!userRoleRepository.existsActive(superAdmin.getId(), SUPER_ADMIN)) {
            Result<UserRoleEntity> grant = UserRoleEntity.grant(UUID.randomUUID(), superAdmin, role.get(), null, now);
            if (grant.isFailure()) {
                return Result.failure(grant);
            }
            userRoleRepository.insert(grant.requireData());
            log.warn("Role {} granted to user {} by bootstrap", SUPER_ADMIN, superAdmin.getId());
        }

        if (credentialRepository.countActiveByUserId(superAdmin.getId()) == 0) {
            String code = enrollmentCodes.issue(superAdmin.getId());
            log.warn("Super admin {} has no passkey. One-time enrollment code (valid for {} minutes): {}",
                    superAdmin.getId(), PasskeyEnrollmentCodes.TTL.toMinutes(), code);
        }

        return Result.ok(superAdmin.getId());
    }

    private Result<UserEntity> register(String email, EnsureSuperAdminCommand command, OffsetDateTime now) {
        Result<UserEntity> registered = UserEntity.register(
                UUID.randomUUID(), command.phoneNumber().orElse(null), email, command.displayName(), now);
        if (registered.isFailure()) {
            return registered;
        }
        UserEntity saved = userRepository.insert(registered.requireData());
        log.warn("Super admin user {} created by bootstrap", saved.getId());
        return Result.ok(saved);
    }
}