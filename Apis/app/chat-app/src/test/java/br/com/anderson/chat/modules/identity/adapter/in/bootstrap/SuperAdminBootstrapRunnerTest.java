package br.com.anderson.chat.modules.identity.adapter.in.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.bootstrap.EnsureSuperAdminCommand;
import br.com.anderson.chat.modules.identity.application.properties.SuperAdminBootstrapProperties;
import br.com.anderson.chat.modules.identity.port.in.bootstrap.EnsureSuperAdminBootstrap;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.core.annotation.Order;

import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class SuperAdminBootstrapRunnerTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String EMAIL = "admin@yggdrasil.dev";
    private static final String PHONE = "+5586999999999";
    private static final String DISPLAY_NAME = "Super Admin";

    @Mock
    private EnsureSuperAdminBootstrap ensureSuperAdmin;
    @Captor
    private ArgumentCaptor<EnsureSuperAdminCommand> commandCaptor;

    private final ApplicationArguments args = mock(ApplicationArguments.class);

    private SuperAdminBootstrapRunner runner(String email, String phone) {
        return new SuperAdminBootstrapRunner(new SuperAdminBootstrapProperties(email, phone, DISPLAY_NAME), ensureSuperAdmin);
    }

    @Nested
    class Disabled {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "\t"})
        void doesNothingWithoutAnEmail(String email) {
            runner(email, PHONE).run(args);

            verifyNoInteractions(ensureSuperAdmin);
        }
    }

    @Nested
    class Enabled {

        @Test
        void buildsTheCommandFromTheProperties() {
            when(ensureSuperAdmin.bootstrap(any())).thenReturn(Result.ok(USER_ID));

            runner(EMAIL, PHONE).run(args);

            verify(ensureSuperAdmin).bootstrap(commandCaptor.capture());
            EnsureSuperAdminCommand command = commandCaptor.getValue();
            assertThat(command.email()).isEqualTo(EMAIL);
            assertThat(command.displayName()).isEqualTo(DISPLAY_NAME);
            assertThat(command.phoneNumber()).contains(PHONE);
            verifyNoMoreInteractions(ensureSuperAdmin);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void sendsAnEmptyPhoneWhenItIsMissingOrBlank(String phone) {
            when(ensureSuperAdmin.bootstrap(any())).thenReturn(Result.ok(USER_ID));

            runner(EMAIL, phone).run(args);

            verify(ensureSuperAdmin).bootstrap(commandCaptor.capture());
            assertThat(commandCaptor.getValue().phoneNumber()).isEqualTo(Optional.empty());
        }

        @Test
        void failsTheStartupWhenTheBootstrapFails() {
            Result<UUID> failure = Result.notFound("Role SUPER_ADMIN not found");
            when(ensureSuperAdmin.bootstrap(any())).thenReturn(failure);

            assertThatThrownBy(() -> runner(EMAIL, PHONE).run(args))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(String.valueOf(failure.getStatus()));
        }

        @Test
        void neverReadsTheApplicationArguments() {
            when(ensureSuperAdmin.bootstrap(any())).thenReturn(Result.ok(USER_ID));

            runner(EMAIL, PHONE).run(args);

            verifyNoInteractions(args);
        }
    }

    @Test
    void runsFirstAmongTheRunners() {
        Order order = SuperAdminBootstrapRunner.class.getAnnotation(Order.class);

        assertThat(order).isNotNull();
        assertThat(order.value()).isEqualTo(1);
    }
}