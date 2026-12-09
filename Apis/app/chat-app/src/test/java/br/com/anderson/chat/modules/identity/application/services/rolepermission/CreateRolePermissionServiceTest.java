package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.CreateRolePermissionCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class CreateRolePermissionServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-08T16:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final OffsetDateTime EARLIER = NOW.minusDays(1);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    private static final String ROLE = "MODERATOR";
    private static final String PERMISSION = "report:read";

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PermissionRepository permissionRepository;

    private Clock clock;

    private CreateRolePermissionService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new CreateRolePermissionService(rolePermissionRepository, roleRepository, permissionRepository, clock);
    }

    private static RoleEntity role() {
        return RoleEntity.create(UUID.randomUUID(), ROLE,
                new RoleEntity.Details("Moderator", null, 0, null, null), ADMIN_ID, EARLIER).requireData();
    }

    private static PermissionEntity permission() {
        return PermissionEntity.create(UUID.randomUUID(), PERMISSION,
                new PermissionEntity.Details("Read reports", null, 0, null), ADMIN_ID, EARLIER).requireData();
    }

    private static CreateRolePermissionCommand command() {
        return new CreateRolePermissionCommand(ROLE, PERMISSION);
    }

    private RoleEntity givenRole(RoleEntity role) {
        when(roleRepository.findByCode(ROLE)).thenReturn(Optional.of(role));
        return role;
    }

    private PermissionEntity givenPermission(PermissionEntity permission) {
        when(permissionRepository.findByCode(PERMISSION)).thenReturn(Optional.of(permission));
        return permission;
    }

    private void insertReturnsWhatItReceives() {
        when(rolePermissionRepository.insert(any(RolePermissionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private RolePermissionEntity captureInserted() {
        ArgumentCaptor<RolePermissionEntity> captor = ArgumentCaptor.forClass(RolePermissionEntity.class);
        verify(rolePermissionRepository, times(1)).insert(captor.capture());
        return captor.getValue();
    }

    @Nested
    class Success {

        @Test
        void returnsCreatedWithThePersistedLink() {
            givenRole(role());
            givenPermission(permission());
            insertReturnsWhatItReceives();

            Result<RolePermissionEntity> result = service.execute(command());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.requireData()).isNotNull();
        }

        @Test
        void insertsALinkBuiltFromBothEntities() {
            RoleEntity role = givenRole(role());
            PermissionEntity permission = givenPermission(permission());
            insertReturnsWhatItReceives();

            service.execute(command());

            RolePermissionEntity inserted = captureInserted();
            assertThat(inserted.getId()).isNotNull();
            assertThat(inserted.getRoleCode()).isEqualTo(ROLE);
            assertThat(inserted.getPermissionCode()).isEqualTo(PERMISSION);
            assertThat(inserted.getVersion()).isZero();
            assertThat(inserted.isActive()).isTrue();
            assertThat(inserted.findRole()).containsSame(role);
            assertThat(inserted.findPermission()).containsSame(permission);
        }

        @Test
        void usesTheInjectedClock() {
            givenRole(role());
            givenPermission(permission());
            insertReturnsWhatItReceives();

            service.execute(command());

            RolePermissionEntity inserted = captureInserted();
            assertThat(inserted.getCreatedAt()).isEqualTo(NOW);
            assertThat(inserted.getUpdatedAt()).isEqualTo(NOW);
        }

        @Test
        void returnsTheInstanceGivenBackByTheRepository() {
            givenRole(role());
            givenPermission(permission());
            RolePermissionEntity persisted = RolePermissionEntity.grant(UUID.randomUUID(), role(), permission(), NOW)
                    .requireData();
            when(rolePermissionRepository.insert(any(RolePermissionEntity.class))).thenReturn(persisted);

            Result<RolePermissionEntity> result = service.execute(command());

            assertThat(result.requireData()).isSameAs(persisted);
        }

        @Test
        void generatesANewIdOnEveryExecution() {
            givenRole(role());
            givenPermission(permission());
            insertReturnsWhatItReceives();
            ArgumentCaptor<RolePermissionEntity> captor = ArgumentCaptor.forClass(RolePermissionEntity.class);

            service.execute(command());
            service.execute(command());

            verify(rolePermissionRepository, times(2)).insert(captor.capture());
            assertThat(captor.getAllValues().get(0).getId()).isNotEqualTo(captor.getAllValues().get(1).getId());
        }

        @Test
        void looksUpWithNormalizedCodes() {
            givenRole(role());
            givenPermission(permission());
            insertReturnsWhatItReceives();

            service.execute(new CreateRolePermissionCommand("  moderator  ", "  REPORT:Read  "));

            verify(roleRepository).findByCode(ROLE);
            verify(permissionRepository).findByCode(PERMISSION);
        }

        @Test
        void findsRoleThenPermissionThenReadsTheClockThenInserts() {
            givenRole(role());
            givenPermission(permission());
            insertReturnsWhatItReceives();

            service.execute(command());

            InOrder order = inOrder(roleRepository, permissionRepository, clock, rolePermissionRepository);
            order.verify(roleRepository).findByCode(ROLE);
            order.verify(permissionRepository).findByCode(PERMISSION);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(rolePermissionRepository).insert(any(RolePermissionEntity.class));
            verifyNoMoreInteractions(roleRepository, permissionRepository, rolePermissionRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void missingRoleReturnsNotFoundAndStopsBeforeThePermission() {
            when(roleRepository.findByCode(ROLE)).thenReturn(Optional.empty());

            Result<RolePermissionEntity> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role not found");
            verifyNoInteractions(permissionRepository, rolePermissionRepository);
            verify(clock, never()).instant();
        }

        @Test
        void missingPermissionReturnsNotFoundAndNeverInserts() {
            givenRole(role());
            when(permissionRepository.findByCode(PERMISSION)).thenReturn(Optional.empty());

            Result<RolePermissionEntity> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Permission not found");
            verifyNoInteractions(rolePermissionRepository);
            verify(clock, never()).instant();
        }
    }

    @Nested
    class InactiveEntities {

        @Test
        void inactiveRoleIsRejectedByTheEntity() {
            RoleEntity inactive = role();
            assertThat(inactive.deactivate(EARLIER).isSuccess()).isTrue();
            givenRole(inactive);
            givenPermission(permission());

            Result<RolePermissionEntity> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Role " + ROLE + " is inactive");
            verifyNoInteractions(rolePermissionRepository);
        }

        @Test
        void inactivePermissionIsRejectedByTheEntity() {
            PermissionEntity inactive = permission();
            assertThat(inactive.deactivate(EARLIER).isSuccess()).isTrue();
            givenRole(role());
            givenPermission(inactive);

            Result<RolePermissionEntity> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Permission " + PERMISSION + " is inactive");
            verifyNoInteractions(rolePermissionRepository);
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void invalidCodesAreRejectedWithoutTouchingAnyRepository() {
            Result<RolePermissionEntity> result = service.execute(new CreateRolePermissionCommand("1ADMIN", "report"));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsOnlyKeys("roleCode", "permissionCode");
            verifyNoInteractions(roleRepository, permissionRepository, rolePermissionRepository);
            verify(clock, never()).instant();
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void duplicateActiveLinkPropagatesUnchanged() {
            givenRole(role());
            givenPermission(permission());
            DuplicateKeyException duplicate = new DuplicateKeyException("uq_role_permissions_pair");
            when(rolePermissionRepository.insert(any(RolePermissionEntity.class))).thenThrow(duplicate);

            assertThatThrownBy(() -> service.execute(command()))
                    .isSameAs(duplicate)
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void exceptionFromTheRoleLookupPropagatesAndNothingElseHappens() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(roleRepository.findByCode(ROLE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(command())).isSameAs(timeout).hasNoCause();
            verifyNoInteractions(permissionRepository, rolePermissionRepository);
        }

        @Test
        void exceptionFromThePermissionLookupPropagatesAndNeverInserts() {
            givenRole(role());
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(permissionRepository.findByCode(PERMISSION)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(command())).isSameAs(timeout);
            verify(rolePermissionRepository, never()).insert(any());
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingAnyRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(roleRepository, permissionRepository, rolePermissionRepository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = CreateRolePermissionService.class.getMethod("execute", CreateRolePermissionCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}