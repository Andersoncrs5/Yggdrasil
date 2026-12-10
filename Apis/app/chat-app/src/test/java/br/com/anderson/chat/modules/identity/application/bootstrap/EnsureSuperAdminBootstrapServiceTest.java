package br.com.anderson.chat.modules.identity.application.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.bootstrap.EnsureSuperAdminCommand;
import br.com.anderson.chat.modules.identity.application.services.webauthn.PasskeyEnrollmentCodes;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class EnsureSuperAdminBootstrapServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID EXISTING_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ROLE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    private static final String EMAIL = "admin@yggdrasil.dev";
    private static final String PHONE = "+5586999999999";
    private static final String DISPLAY_NAME = "Super Admin";
    private static final String SUPER_ADMIN = EnsureSuperAdminBootstrapService.SUPER_ADMIN;

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private WebauthnCredentialRepository credentialRepository;
    @Mock
    private PasskeyEnrollmentCodes enrollmentCodes;
    @Captor
    private ArgumentCaptor<UserEntity> userCaptor;
    @Captor
    private ArgumentCaptor<UserRoleEntity> userRoleCaptor;

    private Clock clock;
    private EnsureSuperAdminBootstrapService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new EnsureSuperAdminBootstrapService(
                userRepository, roleRepository, userRoleRepository, credentialRepository, enrollmentCodes, clock);
    }

    private static RoleEntity superAdminRole() {
        return RoleEntity.create(
                ROLE_ID,
                SUPER_ADMIN,
                new RoleEntity.Details("Super administrador", "Controle total", 3, null, null),
                EXISTING_USER_ID,
                NOW.minusDays(30)).requireData();
    }

    private static UserEntity existingUser() {
        return UserEntity.register(EXISTING_USER_ID, null, EMAIL, DISPLAY_NAME, NOW.minusDays(10)).requireData();
    }

    private static EnsureSuperAdminCommand command(Optional<String> phone) {
        return new EnsureSuperAdminCommand(EMAIL, DISPLAY_NAME, phone);
    }

    private void stubRole() {
        when(roleRepository.findByCode(SUPER_ADMIN)).thenReturn(Optional.of(superAdminRole()));
    }

    private void stubUserInsertEchoesTheEntity() {
        when(userRepository.insert(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class MissingRole {

        @Test
        void returnsNotFoundAndTouchesNothingElse() {
            when(roleRepository.findByCode(SUPER_ADMIN)).thenReturn(Optional.empty());

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            verifyNoInteractions(userRepository, userRoleRepository, credentialRepository, enrollmentCodes);
        }
    }

    @Nested
    class ExistingUser {

        private UserEntity user;

        @BeforeEach
        void stub() {
            stubRole();
            user = existingUser();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        }

        @Test
        void isIdempotentWhenTheRoleIsAlreadyActive() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(true);

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isEqualTo(EXISTING_USER_ID);
            verify(userRepository, never()).insert(any());
            verify(userRoleRepository, never()).insert(any());
        }

        @Test
        void grantsTheRoleAsSystemWhenMissing() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(false);

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            verify(userRoleRepository).insert(userRoleCaptor.capture());
            UserRoleEntity granted = userRoleCaptor.getValue();

            assertThat(result.requireData()).isEqualTo(EXISTING_USER_ID);
            assertThat(granted.getUserId()).isEqualTo(EXISTING_USER_ID);
            assertThat(granted.getRoleCode()).isEqualTo(SUPER_ADMIN);
            assertThat(granted.getGrantedBy()).isNull();
            assertThat(granted.getGrantedAt()).isEqualTo(NOW);
            verify(userRepository, never()).insert(any());
        }

        @Test
        void doesNotUseThePhoneOfTheCommandForAnExistingUser() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(true);

            service.bootstrap(command(Optional.of(PHONE)));

            assertThat(user.getPhone()).isNull();
            verify(userRepository, never()).insert(any());
        }

        @Test
        void followsTheExpectedOrder() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(false);

            service.bootstrap(command(Optional.empty()));

            InOrder order = inOrder(clock, roleRepository, userRepository, userRoleRepository);
            order.verify(clock).instant();
            order.verify(roleRepository).findByCode(SUPER_ADMIN);
            order.verify(userRepository).findByEmail(EMAIL);
            order.verify(userRoleRepository).existsActive(EXISTING_USER_ID, SUPER_ADMIN);
            order.verify(userRoleRepository).insert(any(UserRoleEntity.class));
            verifyNoMoreInteractions(roleRepository, userRepository, userRoleRepository);
        }
    }

    @Nested
    class UserThatCannotLogin {

        @Test
        void returnsConflictWithoutGranting() {
            stubRole();
            UserEntity user = existingUser();
            assertThat(user.delete(NOW.minusDays(1)).isSuccess()).isTrue();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            verifyNoInteractions(userRoleRepository, credentialRepository, enrollmentCodes);
            verify(userRepository, never()).insert(any());
        }
    }

    @Nested
    class NewUser {

        @BeforeEach
        void stub() {
            stubRole();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        }

        @Test
        void registersTheUserWithEmailOnlyAndGrantsTheRole() {
            stubUserInsertEchoesTheEntity();
            when(userRoleRepository.existsActive(any(UUID.class), any(String.class))).thenReturn(false);

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            verify(userRepository).insert(userCaptor.capture());
            verify(userRoleRepository).insert(userRoleCaptor.capture());
            UserEntity created = userCaptor.getValue();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isEqualTo(created.getId());
            assertThat(created.getEmail()).isEqualTo(EMAIL);
            assertThat(created.getPhone()).isNull();
            assertThat(created.getDisplayName()).isEqualTo(DISPLAY_NAME);
            assertThat(created.getCreatedAt()).isEqualTo(NOW);
            assertThat(created.canLogin()).isTrue();
            assertThat(userRoleCaptor.getValue().getUserId()).isEqualTo(created.getId());
            assertThat(userRoleCaptor.getValue().getRoleCode()).isEqualTo(SUPER_ADMIN);
        }

        @Test
        void registersThePhoneWhenPresent() {
            stubUserInsertEchoesTheEntity();
            when(userRoleRepository.existsActive(any(UUID.class), any(String.class))).thenReturn(false);

            service.bootstrap(command(Optional.of(PHONE)));

            verify(userRepository).insert(userCaptor.capture());
            assertThat(userCaptor.getValue().getPhone()).isEqualTo(PHONE);
        }

        @Test
        void insertsTheUserBeforeGrantingTheRole() {
            stubUserInsertEchoesTheEntity();
            when(userRoleRepository.existsActive(any(UUID.class), any(String.class))).thenReturn(false);

            service.bootstrap(command(Optional.empty()));

            InOrder order = inOrder(roleRepository, userRepository, userRoleRepository);
            order.verify(roleRepository).findByCode(SUPER_ADMIN);
            order.verify(userRepository).findByEmail(EMAIL);
            order.verify(userRepository).insert(any(UserEntity.class));
            order.verify(userRoleRepository).existsActive(any(UUID.class), any(String.class));
            order.verify(userRoleRepository).insert(any(UserRoleEntity.class));
            verifyNoMoreInteractions(roleRepository, userRepository, userRoleRepository);
        }

        @Test
        void invalidPhoneFailsWithoutPersistingAnything() {
            Result<UUID> result = service.bootstrap(command(Optional.of("40028922")));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isNotEqualTo(404).isNotEqualTo(409);
            verify(userRepository, never()).insert(any());
            verifyNoInteractions(userRoleRepository, credentialRepository, enrollmentCodes);
        }
    }

    @Nested
    class PasskeyEnrollment {

        @BeforeEach
        void stub() {
            stubRole();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existingUser()));
        }

        @Test
        void issuesAOneTimeEnrollmentCodeWhenTheSuperAdminHasNoPasskey() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(true);
            when(credentialRepository.countActiveByUserId(EXISTING_USER_ID)).thenReturn(0L);
            when(enrollmentCodes.issue(EXISTING_USER_ID)).thenReturn(EXISTING_USER_ID + ".secret");

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            assertThat(result.requireData()).isEqualTo(EXISTING_USER_ID);
            verify(enrollmentCodes).issue(EXISTING_USER_ID);
            verifyNoMoreInteractions(enrollmentCodes);
        }

        @Test
        void doesNotIssueACodeWhenAPasskeyAlreadyExists() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(true);
            when(credentialRepository.countActiveByUserId(EXISTING_USER_ID)).thenReturn(1L);

            Result<UUID> result = service.bootstrap(command(Optional.empty()));

            assertThat(result.requireData()).isEqualTo(EXISTING_USER_ID);
            verifyNoInteractions(enrollmentCodes);
        }

        @Test
        void grantsTheRoleBeforeCheckingPasskeysAndIssuingTheCode() {
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(false);
            when(credentialRepository.countActiveByUserId(EXISTING_USER_ID)).thenReturn(0L);
            when(enrollmentCodes.issue(EXISTING_USER_ID)).thenReturn(EXISTING_USER_ID + ".secret");

            service.bootstrap(command(Optional.empty()));

            InOrder order = inOrder(userRoleRepository, credentialRepository, enrollmentCodes);
            order.verify(userRoleRepository).existsActive(EXISTING_USER_ID, SUPER_ADMIN);
            order.verify(userRoleRepository).insert(any(UserRoleEntity.class));
            order.verify(credentialRepository).countActiveByUserId(EXISTING_USER_ID);
            order.verify(enrollmentCodes).issue(EXISTING_USER_ID);
        }
    }

    @Nested
    class EmailNormalization {

        @Test
        void stripsAndLowercasesBeforeSearching() {
            stubRole();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existingUser()));
            when(userRoleRepository.existsActive(EXISTING_USER_ID, SUPER_ADMIN)).thenReturn(true);

            service.bootstrap(new EnsureSuperAdminCommand("  Admin@YGGDRASIL.dev ", DISPLAY_NAME, Optional.empty()));

            verify(userRepository).findByEmail(EMAIL);
        }
    }

    @Test
    void bootstrapIsTransactional() throws NoSuchMethodException {
        Method method = EnsureSuperAdminBootstrapService.class.getMethod("bootstrap", EnsureSuperAdminCommand.class);

        assertThat(method.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(method.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}