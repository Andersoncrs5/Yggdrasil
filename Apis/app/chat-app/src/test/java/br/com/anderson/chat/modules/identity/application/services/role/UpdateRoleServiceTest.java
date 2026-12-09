package br.com.anderson.chat.modules.identity.application.services.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.roles.UpdateRoleCommand;
import br.com.anderson.chat.modules.identity.application.dto.role.request.UpdateRoleDTO;
import br.com.anderson.chat.modules.identity.application.services.roles.UpdateRoleService;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class UpdateRoleServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-07T13:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final OffsetDateTime EARLIER = NOW.minusDays(1);

    private static final UUID ROLE_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000b1");
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    private static final String CODE = "MODERATOR";
    private static final String OLD_NAME = "Moderator";
    private static final String OLD_DESCRIPTION = "Moderates reports";
    private static final int OLD_ORDER = 10;
    private static final String OLD_ICON = "shield";
    private static final String OLD_COLOR = "blue";

    @Mock
    private RoleRepository roleRepository;

    private Clock clock;

    private UpdateRoleService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new UpdateRoleService(roleRepository, clock);
    }

    private static RoleEntity existingRole() {
        return RoleEntity.create(
                ROLE_ID,
                CODE,
                new RoleEntity.Details(OLD_NAME, OLD_DESCRIPTION, OLD_ORDER, OLD_ICON, OLD_COLOR),
                ADMIN_ID,
                EARLIER).requireData();
    }

    private static RoleEntity systemRole() {
        return RoleEntity.builder()
                .id(ROLE_ID)
                .version(0)
                .createdAt(EARLIER)
                .updatedAt(EARLIER)
                .code("USER")
                .name("User")
                .displayOrder(0)
                .active(true)
                .system(true)
                .build();
    }

    private static UpdateRoleDTO dto(long version, String name, String description, Integer displayOrder,
                                     String iconKey, String colorKey) {
        return new UpdateRoleDTO(version, name, description, displayOrder, iconKey, colorKey);
    }

    private static UpdateRoleDTO validChange(long version) {
        return dto(version, "Moderator L2", "Moderates appeals", 20, "gavel", "red");
    }

    private static UpdateRoleCommand command(UpdateRoleDTO dto) {
        return new UpdateRoleCommand(ROLE_ID, dto);
    }

    private RoleEntity givenLocked(RoleEntity role) {
        when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
        return role;
    }

    private void updateReturnsWhatItReceives() {
        when(roleRepository.update(any(RoleEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class Success {

        @Test
        void returnsOkWithTheUpdatedRole() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            Result<RoleEntity> result = service.execute(command(validChange(role.getVersion())));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            RoleEntity updated = result.requireData();
            assertThat(updated.getName()).isEqualTo("Moderator L2");
            assertThat(updated.getDescription()).isEqualTo("Moderates appeals");
            assertThat(updated.getDisplayOrder()).isEqualTo(20);
            assertThat(updated.getIconKey()).isEqualTo("gavel");
            assertThat(updated.getColorKey()).isEqualTo("red");
        }

        @Test
        void neverChangesTheCode() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            RoleEntity updated = service.execute(command(validChange(role.getVersion()))).requireData();

            assertThat(updated.getCode()).isEqualTo(CODE);
        }

        @Test
        void normalizesValuesThroughTheEntity() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            RoleEntity updated = service.execute(command(
                    dto(role.getVersion(), "  Spaced Name  ", "   ", 3, "  GAVEL  ", "  "))).requireData();

            assertThat(updated.getName()).isEqualTo("Spaced Name");
            assertThat(updated.getDescription()).isNull();
            assertThat(updated.getIconKey()).isEqualTo("gavel");
            assertThat(updated.getColorKey()).isNull();
        }

        @Test
        void touchesUpdatedAtWithTheInjectedClock() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            RoleEntity updated = service.execute(command(validChange(role.getVersion()))).requireData();

            assertThat(updated.getUpdatedAt()).isEqualTo(NOW);
            assertThat(updated.getCreatedAt()).isEqualTo(EARLIER);
        }

        @Test
        void persistsTheSameInstanceThatWasLocked() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            service.execute(command(validChange(role.getVersion())));

            verify(roleRepository, times(1)).update(same(role));
        }

        @Test
        void returnsTheInstanceGivenBackByTheRepository() {
            RoleEntity role = givenLocked(existingRole());
            RoleEntity persisted = existingRole();
            when(roleRepository.update(role)).thenReturn(persisted);

            Result<RoleEntity> result = service.execute(command(validChange(role.getVersion())));

            assertThat(result.requireData()).isSameAs(persisted).isNotSameAs(role);
        }

        @Test
        void locksThenReadsTheClockThenUpdatesAndNothingElse() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            service.execute(command(validChange(role.getVersion())));

            InOrder order = inOrder(roleRepository, clock);
            order.verify(roleRepository).findByIdForUpdate(ROLE_ID);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(roleRepository).update(role);
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void neverUsesOtherLookups() {
            RoleEntity role = givenLocked(existingRole());
            updateReturnsWhatItReceives();

            service.execute(command(validChange(role.getVersion())));

            verify(roleRepository, never()).findById(any());
            verify(roleRepository, never()).findByIdAndVersionForUpdate(any(), anyLong());
            verify(roleRepository, never()).findByCode(any());
        }
    }

    @Nested
    class NoChange {

        @Test
        void sameDetailsReturnOkWithoutUpdating() {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(
                    dto(role.getVersion(), OLD_NAME, OLD_DESCRIPTION, OLD_ORDER, OLD_ICON, OLD_COLOR)));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(role);
            verify(roleRepository, never()).update(any());
        }

        @Test
        void detailsEqualAfterNormalizationAlsoSkipTheUpdate() {
            RoleEntity role = givenLocked(existingRole());

            service.execute(command(
                    dto(role.getVersion(), "  Moderator  ", "  Moderates reports  ", OLD_ORDER, "  SHIELD ", " BLUE ")));

            verify(roleRepository, never()).update(any());
        }

        @Test
        void keepsVersionAndUpdatedAtUntouched() {
            RoleEntity role = givenLocked(existingRole());
            long versionBefore = role.getVersion();

            service.execute(command(
                    dto(role.getVersion(), OLD_NAME, OLD_DESCRIPTION, OLD_ORDER, OLD_ICON, OLD_COLOR)));

            assertThat(role.getVersion()).isEqualTo(versionBefore);
            assertThat(role.getUpdatedAt()).isEqualTo(EARLIER);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundAndNeverUpdates() {
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.empty());

            Result<RoleEntity> result = service.execute(command(validChange(0)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role not found");
            verify(roleRepository, times(1)).findByIdForUpdate(ROLE_ID);
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void doesNotReadTheClock() {
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.empty());

            service.execute(command(validChange(0)));

            verify(clock, never()).instant();
        }
    }

    @Nested
    class VersionConflict {

        @Test
        void returnsConflictWhenTheVersionIsStale() {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(validChange(role.getVersion() + 1)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Role was modified by another request");
        }

        @Test
        void leavesTheRoleUntouchedAndNeverUpdates() {
            RoleEntity role = givenLocked(existingRole());

            service.execute(command(validChange(role.getVersion() + 1)));

            assertThat(role.getName()).isEqualTo(OLD_NAME);
            assertThat(role.getDisplayOrder()).isEqualTo(OLD_ORDER);
            assertThat(role.getUpdatedAt()).isEqualTo(EARLIER);
            verify(roleRepository, never()).update(any());
            verify(clock, never()).instant();
        }
    }

    @Nested
    class DomainValidation {

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        void blankNameIsRejected(String name) {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), name, null, 0, null, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("name", List.of("is required"));
            verify(roleRepository, never()).update(any());
        }

        @Test
        void tooLongNameIsRejected() {
            RoleEntity role = givenLocked(existingRole());
            String name = "n".repeat(RoleEntity.NAME_MAX_LENGTH + 1);

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), name, null, 0, null, null)));

            assertThat(result.getValidationErrors()).containsEntry("name", List.of("exceeds the allowed size"));
            verify(roleRepository, never()).update(any());
        }

        @Test
        void tooLongDescriptionIsRejected() {
            RoleEntity role = givenLocked(existingRole());
            String description = "d".repeat(RoleEntity.DESCRIPTION_MAX_LENGTH + 1);

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), OLD_NAME, description, 0, null, null)));

            assertThat(result.getValidationErrors()).containsEntry("description", List.of("exceeds the allowed size"));
            verify(roleRepository, never()).update(any());
        }

        @Test
        void negativeDisplayOrderIsRejected() {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), OLD_NAME, null, -1, null, null)));

            assertThat(result.getValidationErrors())
                    .containsEntry("displayOrder", List.of("must be greater than or equal to 0"));
            verify(roleRepository, never()).update(any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"1gavel", "-gavel", "gavel key", "gavel_key", "gavel.key"})
        void invalidIconKeyIsRejected(String iconKey) {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), OLD_NAME, null, 0, iconKey, null)));

            assertThat(result.getValidationErrors()).containsKey("iconKey");
            verify(roleRepository, never()).update(any());
        }

        @Test
        void invalidColorKeyIsRejected() {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), OLD_NAME, null, 0, null, "Blue Sky")));

            assertThat(result.getValidationErrors()).containsKey("colorKey");
            verify(roleRepository, never()).update(any());
        }

        @Test
        void reportsEveryInvalidFieldAtOnce() {
            RoleEntity role = givenLocked(existingRole());

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), "", null, -1, "Bad Icon", "Bad Color")));

            assertThat(result.getValidationErrors()).containsKeys("name", "displayOrder", "iconKey", "colorKey");
            verify(roleRepository, never()).update(any());
        }

        @Test
        void leavesTheRoleUntouchedOnValidationFailure() {
            RoleEntity role = givenLocked(existingRole());

            service.execute(command(dto(role.getVersion(), "", "new description", 99, null, null)));

            assertThat(role.getName()).isEqualTo(OLD_NAME);
            assertThat(role.getDescription()).isEqualTo(OLD_DESCRIPTION);
            assertThat(role.getDisplayOrder()).isEqualTo(OLD_ORDER);
            assertThat(role.getUpdatedAt()).isEqualTo(EARLIER);
        }
    }

    @Nested
    class SystemRole {

        @Test
        void detailsOfASystemRoleCanBeEdited() {
            RoleEntity role = givenLocked(systemRole());
            updateReturnsWhatItReceives();

            Result<RoleEntity> result = service.execute(command(dto(role.getVersion(), "Member", null, 1, null, null)));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().getName()).isEqualTo("Member");
            assertThat(result.requireData().getCode()).isEqualTo("USER");
            assertThat(result.requireData().isSystem()).isTrue();
            verify(roleRepository).update(role);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionFromTheLockPropagatesAndNothingElseHappens() {
            IllegalStateException noTransaction = new IllegalStateException("findByIdForUpdate requires an active transaction");
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenThrow(noTransaction);

            assertThatThrownBy(() -> service.execute(command(validChange(0))))
                    .isSameAs(noTransaction)
                    .hasNoCause();
            verify(roleRepository, never()).update(any());
        }

        @Test
        void optimisticLockFailureFromUpdatePropagatesUnchanged() {
            RoleEntity role = givenLocked(existingRole());
            OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
            when(roleRepository.update(role)).thenThrow(stale);

            assertThatThrownBy(() -> service.execute(command(validChange(role.getVersion())))).isSameAs(stale);
        }

        @Test
        void integrityViolationFromUpdatePropagatesUnchanged() {
            RoleEntity role = givenLocked(existingRole());
            DataIntegrityViolationException violation = new DataIntegrityViolationException("ck_roles_icon_key");
            when(roleRepository.update(role)).thenThrow(violation);

            assertThatThrownBy(() -> service.execute(command(validChange(role.getVersion())))).isSameAs(violation);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(roleRepository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = UpdateRoleService.class.getMethod("execute", UpdateRoleCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}