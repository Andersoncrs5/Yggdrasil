package br.com.anderson.chat.modules.identity.port.in.bootstrap;

import br.com.anderson.chat.modules.identity.application.commands.bootstrap.EnsureSuperAdminCommand;
import br.com.anderson.chat.shared.contracts.bootstraps.Bootstrap;

import java.util.UUID;

public interface EnsureSuperAdminBootstrap extends Bootstrap<EnsureSuperAdminCommand, UUID> {
}