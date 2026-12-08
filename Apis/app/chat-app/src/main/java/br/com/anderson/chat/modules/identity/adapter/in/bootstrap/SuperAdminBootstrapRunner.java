package br.com.anderson.chat.modules.identity.adapter.in.bootstrap;

import br.com.anderson.chat.modules.identity.application.commands.bootstrap.EnsureSuperAdminCommand;
import br.com.anderson.chat.modules.identity.application.properties.SuperAdminBootstrapProperties;
import br.com.anderson.chat.modules.identity.port.in.bootstrap.EnsureSuperAdminBootstrap;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private final SuperAdminBootstrapProperties properties;
    private final EnsureSuperAdminBootstrap ensureSuperAdmin;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            log.info("Super admin bootstrap disabled: chat.identity.bootstrap.super-admin.email is not set");
            return;
        }

        EnsureSuperAdminCommand command = new EnsureSuperAdminCommand(
                properties.email(),
                properties.displayName(),
                Optional.ofNullable(properties.phoneNumber()).filter(phone -> !phone.isBlank()));

        Result<UUID> result = ensureSuperAdmin.bootstrap(command);
        if (result.isFailure()) {
            throw new IllegalStateException("Super admin bootstrap failed with status " + result.getStatus());
        }
        log.info("Super admin ensured: userId={}", result.requireData());
    }
}