package br.com.anderson.chat.modules.identity.application.services.role;

import br.com.anderson.chat.modules.identity.application.commands.roles.CreateRoleCommand;
import br.com.anderson.chat.modules.identity.application.dto.role.request.CreateRoleDTO;
import br.com.anderson.chat.modules.identity.application.services.roles.CreateRoleService;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateRoleServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-04T16:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private RoleRepository roleRepository;

    private Clock clock;

    private CreateRoleService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new CreateRoleService(roleRepository, clock);
    }

    private static CreateRoleDTO dto(String code, String name, String description, Integer displayOrder,
                                     String iconKey, String colorKey) {
        return new CreateRoleDTO(code, name, description, displayOrder, iconKey, colorKey);
    }

    private static CreateRoleDTO validDto() {
        return dto("MODERATOR", "Moderator", "Moderates reports", 10, "shield", "blue");
    }

    private static CreateRoleCommand command(CreateRoleDTO dto) {
        return new CreateRoleCommand(dto, ADMIN_ID);
    }

    private void insertReturnsWhatItReceives() {
        when(roleRepository.insert(any(RoleEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private RoleEntity captureInserted() {
        ArgumentCaptor<RoleEntity> captor = ArgumentCaptor.forClass(RoleEntity.class);
        verify(roleRepository, times(1)).insert(captor.capture());
        return captor.getValue();
    }

    @Nested
    class Success {

        @Test
        void returnsCreatedWithThePersistedRole() {
            insertReturnsWhatItReceives();

            Result<RoleEntity> result = service.execute(command(validDto()));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.requireData()).isNotNull();
        }

        @Test
        void insertsARoleBuiltFromTheCommand() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            RoleEntity inserted = captureInserted();
            assertThat(inserted.getId()).isNotNull();
            assertThat(inserted.getCode()).isEqualTo("MODERATOR");
            assertThat(inserted.getName()).isEqualTo("Moderator");
            assertThat(inserted.getDescription()).isEqualTo("Moderates reports");
            assertThat(inserted.getDisplayOrder()).isEqualTo(10);
            assertThat(inserted.getIconKey()).isEqualTo("shield");
            assertThat(inserted.getColorKey()).isEqualTo("blue");
            assertThat(inserted.getCreatedBy()).isEqualTo(ADMIN_ID);
            assertThat(inserted.isCreatedBySystem()).isFalse();
        }

        @Test
        void newRolesAreAlwaysActiveAndNeverSystem() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            RoleEntity inserted = captureInserted();
            assertThat(inserted.isActive()).isTrue();
            assertThat(inserted.isSystem()).isFalse();
            assertThat(inserted.isEffective()).isTrue();
            assertThat(inserted.getVersion()).isZero();
            assertThat(inserted.isDeleted()).isFalse();
        }

        @Test
        void normalizesValuesThroughTheEntity() {
            insertReturnsWhatItReceives();

            service.execute(command(dto("  moderator  ", "  Moderator  ", "   ", 0, "  SHIELD  ", "  ")));

            RoleEntity inserted = captureInserted();
            assertThat(inserted.getCode()).isEqualTo("MODERATOR");
            assertThat(inserted.getName()).isEqualTo("Moderator");
            assertThat(inserted.getDescription()).isNull();
            assertThat(inserted.getIconKey()).isEqualTo("shield");
            assertThat(inserted.getColorKey()).isNull();
        }

        @Test
        void missingDisplayOrderDefaultsToZero() {
            insertReturnsWhatItReceives();

            service.execute(command(dto("MODERATOR", "Moderator", null, null, null, null)));

            assertThat(captureInserted().getDisplayOrder()).isZero();
        }

        @Test
        void usesTheInjectedClock() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            RoleEntity inserted = captureInserted();
            assertThat(inserted.getCreatedAt()).isEqualTo(NOW);
            assertThat(inserted.getUpdatedAt()).isEqualTo(NOW);
        }

        @Test
        void returnsTheInstanceGivenBackByTheRepository() {
            RoleEntity persisted = RoleEntity.create(UUID.randomUUID(), "MODERATOR",
                    validDto().toDetails(), ADMIN_ID, NOW).requireData();
            when(roleRepository.insert(any(RoleEntity.class))).thenReturn(persisted);

            Result<RoleEntity> result = service.execute(command(validDto()));

            assertThat(result.requireData()).isSameAs(persisted);
        }

        @Test
        void generatesANewIdOnEveryExecution() {
            insertReturnsWhatItReceives();
            ArgumentCaptor<RoleEntity> captor = ArgumentCaptor.forClass(RoleEntity.class);

            service.execute(command(validDto()));
            service.execute(command(dto("SUPPORT", "Support", null, 1, null, null)));

            verify(roleRepository, times(2)).insert(captor.capture());
            assertThat(captor.getAllValues().get(0).getId()).isNotEqualTo(captor.getAllValues().get(1).getId());
        }

        @Test
        void readsTheClockBeforeInsertingAndDoesNothingElse() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            InOrder order = inOrder(clock, roleRepository);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(roleRepository).insert(any(RoleEntity.class));
            verifyNoMoreInteractions(roleRepository);
        }
    }

    @Nested
    class DomainGuardsCheckConstraints {

        @ParameterizedTest
        @ValueSource(strings = {"A", "1ADMIN", "_ADMIN", "ADMIN ROLE", "ADMIN-ROLE", "ADMIN1", "ROLE_WITH_MORE_THAN_THIRTY_TWO_CH"})
        void invalidCodeIsRejectedBeforeReachingCkRolesCode(String code) {
            Result<RoleEntity> result = service.execute(command(dto(code, "Name", null, 0, null, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("code");
            verifyNoInteractions(roleRepository);
        }

        @Test
        void negativeDisplayOrderIsRejectedBeforeReachingCkRolesDisplayOrder() {
            Result<RoleEntity> result = service.execute(command(dto("MODERATOR", "Moderator", null, -1, null, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors())
                    .containsEntry("displayOrder", List.of("must be greater than or equal to 0"));
            verifyNoInteractions(roleRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"1shield", "-shield", "shield key", "shield_key", "shield.key", "a234567890123456789012345678901234"})
        void invalidIconKeyIsRejectedBeforeReachingCkRolesIconKey(String iconKey) {
            Result<RoleEntity> result = service.execute(command(dto("MODERATOR", "Moderator", null, 0, iconKey, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("iconKey");
            verifyNoInteractions(roleRepository);
        }

        @Test
        void invalidColorKeyIsRejectedEvenWithoutADatabaseCheck() {
            Result<RoleEntity> result = service.execute(command(dto("MODERATOR", "Moderator", null, 0, null, "Blue Sky")));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("colorKey");
            verifyNoInteractions(roleRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        void blankNameIsRejectedBeforeReachingNotNull(String name) {
            Result<RoleEntity> result = service.execute(command(dto("MODERATOR", name, null, 0, null, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("name", List.of("is required"));
            verifyNoInteractions(roleRepository);
        }

        @Test
        void tooLongNameIsRejectedBeforeReachingTheColumnLimit() {
            String name = "n".repeat(RoleEntity.NAME_MAX_LENGTH + 1);

            Result<RoleEntity> result = service.execute(command(dto("MODERATOR", name, null, 0, null, null)));

            assertThat(result.getValidationErrors()).containsEntry("name", List.of("exceeds the allowed size"));
            verifyNoInteractions(roleRepository);
        }

        @Test
        void tooLongDescriptionIsRejectedBeforeReachingTheColumnLimit() {
            String description = "d".repeat(RoleEntity.DESCRIPTION_MAX_LENGTH + 1);

            Result<RoleEntity> result = service.execute(command(dto("MODERATOR", "Moderator", description, 0, null, null)));

            assertThat(result.getValidationErrors()).containsEntry("description", List.of("exceeds the allowed size"));
            verifyNoInteractions(roleRepository);
        }

        @Test
        void reportsEveryInvalidFieldAtOnce() {
            Result<RoleEntity> result = service.execute(command(dto("bad code", "", null, -1, "Bad Icon", "Bad Color")));

            assertThat(result.getValidationErrors())
                    .containsKeys("code", "name", "displayOrder", "iconKey", "colorKey");
            verifyNoInteractions(roleRepository);
        }

        @Test
        void doesNotReadAnythingElseWhenValidationFails() {
            service.execute(command(dto("bad code", "Name", null, 0, null, null)));

            verifyNoInteractions(roleRepository);
            verify(clock, atLeastOnce()).instant();
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void duplicateCodePropagatesUnchanged() {
            DuplicateKeyException duplicate = new DuplicateKeyException("uq_roles_code");
            when(roleRepository.insert(any(RoleEntity.class))).thenThrow(duplicate);

            assertThatThrownBy(() -> service.execute(command(validDto())))
                    .isSameAs(duplicate)
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void foreignKeyViolationPropagatesUnchanged() {
            DataIntegrityViolationException fk = new DataIntegrityViolationException("fk_roles_created_by");
            when(roleRepository.insert(any(RoleEntity.class))).thenThrow(fk);

            assertThatThrownBy(() -> service.execute(command(validDto()))).isSameAs(fk);
        }

        @Test
        void unexpectedExceptionsAreNotWrapped() {
            IllegalStateException boom = new IllegalStateException("boom");
            when(roleRepository.insert(any(RoleEntity.class))).thenThrow(boom);

            assertThatThrownBy(() -> service.execute(command(validDto())))
                    .isExactlyInstanceOf(IllegalStateException.class)
                    .isSameAs(boom)
                    .hasNoCause();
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
            Method execute = CreateRoleService.class.getMethod("execute", CreateRoleCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}