package br.com.anderson.chat.modules.identity.application.services.user;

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

import br.com.anderson.chat.modules.identity.application.commands.user.UpdateUserCommand;
import br.com.anderson.chat.modules.identity.application.dto.user.request.UpdateUserDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class UpdateUserServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-04T16:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final OffsetDateTime EARLIER = NOW.minusDays(1);

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");

    private static final String OLD_DISPLAY_NAME = "Old Name";
    private static final String OLD_USERNAME = "old_user";
    private static final String OLD_BIO = "old bio";
    private static final String OLD_AVATAR = "avatars/old.png";

    @Mock
    private UserRepository userRepository;

    private Clock clock;

    private UpdateUserService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new UpdateUserService(userRepository, clock);
    }

    private static UserEntity existingUser() {
        UserEntity user = UserEntity.register(USER_ID, "+5586995392456", "anderson@example.com", OLD_DISPLAY_NAME, EARLIER)
                .requireData();
        assertThat(user.changeUsername(OLD_USERNAME, EARLIER).isSuccess()).isTrue();
        assertThat(user.changeBio(OLD_BIO, EARLIER).isSuccess()).isTrue();
        assertThat(user.changeAvatar(OLD_AVATAR, EARLIER).isSuccess()).isTrue();
        return user;
    }

    private static UpdateUserCommand command(long version, String displayName, String username, String bio, String avatarKey) {
        return new UpdateUserCommand(USER_ID, new UpdateUserDTO(version, displayName, username, bio, avatarKey));
    }

    private UserEntity givenExistingUser() {
        UserEntity user = existingUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        return user;
    }

    private void updateReturnsWhatItReceives() {
        when(userRepository.update(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class Success {

        @Test
        void updatesAllInformedFieldsAndReturnsOk() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            Result<UserEntity> result = service.execute(
                    command(user.getVersion(), "New Name", "new_user", "new bio", "avatars/new.png"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            UserEntity updated = result.requireData();
            assertThat(updated.getDisplayName()).isEqualTo("New Name");
            assertThat(updated.getUsername()).isEqualTo("new_user");
            assertThat(updated.getBio()).isEqualTo("new bio");
            assertThat(updated.getAvatarKey()).isEqualTo("avatars/new.png");
        }

        @Test
        void updatesTheSameInstanceThatWasLoaded() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            service.execute(command(user.getVersion(), "New Name", null, null, null));

            verify(userRepository, times(1)).update(org.mockito.ArgumentMatchers.same(user));
        }

        @Test
        void returnsTheInstanceGivenBackByTheRepository() {
            UserEntity user = givenExistingUser();
            UserEntity persisted = existingUser();
            when(userRepository.update(user)).thenReturn(persisted);

            Result<UserEntity> result = service.execute(command(user.getVersion(), "New Name", null, null, null));

            assertThat(result.requireData()).isSameAs(persisted).isNotSameAs(user);
        }

        @Test
        void normalizesValuesThroughTheEntity() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            UserEntity updated = service.execute(
                    command(user.getVersion(), "  Spaced Name  ", "Mixed_Case", "  trimmed bio  ", null)).requireData();

            assertThat(updated.getDisplayName()).isEqualTo("Spaced Name");
            assertThat(updated.getUsername()).isEqualTo("mixed_case");
            assertThat(updated.getBio()).isEqualTo("trimmed bio");
        }

        @Test
        void keepsFieldsThatWereNotInformed() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            UserEntity updated = service.execute(command(user.getVersion(), "New Name", null, null, null)).requireData();

            assertThat(updated.getDisplayName()).isEqualTo("New Name");
            assertThat(updated.getUsername()).isEqualTo(OLD_USERNAME);
            assertThat(updated.getBio()).isEqualTo(OLD_BIO);
            assertThat(updated.getAvatarKey()).isEqualTo(OLD_AVATAR);
        }

        @Test
        void emptyStringsRemoveOptionalFields() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            UserEntity updated = service.execute(command(user.getVersion(), null, "", "", "")).requireData();

            assertThat(updated.getUsername()).isNull();
            assertThat(updated.getBio()).isNull();
            assertThat(updated.getAvatarKey()).isNull();
            assertThat(updated.getDisplayName()).isEqualTo(OLD_DISPLAY_NAME);
        }

        @Test
        void touchesUpdatedAtWithTheInjectedClock() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            UserEntity updated = service.execute(command(user.getVersion(), "New Name", null, null, null)).requireData();

            assertThat(updated.getUpdatedAt()).isEqualTo(NOW);
            assertThat(updated.getCreatedAt()).isEqualTo(EARLIER);
        }

        @Test
        void loadsThenReadsTheClockThenUpdates() {
            UserEntity user = givenExistingUser();
            updateReturnsWhatItReceives();

            service.execute(command(user.getVersion(), "New Name", null, null, null));

            InOrder order = inOrder(userRepository, clock);
            order.verify(userRepository).findById(USER_ID);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(userRepository).update(user);
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundAndNeverUpdates() {
            when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

            Result<UserEntity> result = service.execute(command(0, "New Name", null, null, null));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User not found");
            verify(userRepository, times(1)).findById(USER_ID);
            verify(userRepository, never()).update(any());
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void doesNotReadTheClockWhenTheUserIsMissing() {
            when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

            service.execute(command(0, "New Name", null, null, null));

            verifyNoInteractions(clock);
        }
    }

    @Nested
    class VersionConflict {

        @Test
        void returnsConflictWhenTheVersionDiffers() {
            UserEntity user = givenExistingUser();

            Result<UserEntity> result = service.execute(command(user.getVersion() + 1, "New Name", null, null, null));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("User was modified by another request");
            verify(userRepository, never()).update(any());
        }

        @Test
        void leavesTheEntityUntouchedOnConflict() {
            UserEntity user = givenExistingUser();

            service.execute(command(user.getVersion() + 1, "New Name", "new_user", "new bio", "avatars/new.png"));

            assertThat(user.getDisplayName()).isEqualTo(OLD_DISPLAY_NAME);
            assertThat(user.getUsername()).isEqualTo(OLD_USERNAME);
            assertThat(user.getBio()).isEqualTo(OLD_BIO);
            assertThat(user.getAvatarKey()).isEqualTo(OLD_AVATAR);
            assertThat(user.getUpdatedAt()).isEqualTo(EARLIER);
            verifyNoInteractions(clock);
        }
    }

    @Nested
    class DomainFailure {

        @Test
        void invalidUsernameFailsWithValidationErrorAndNeverUpdates() {
            UserEntity user = givenExistingUser();

            Result<UserEntity> result = service.execute(command(user.getVersion(), null, "ab", null, null));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.hasValidationErrors()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("username");
            verify(userRepository, never()).update(any());
        }

        @Test
        void blankDisplayNameFailsWithValidationError() {
            UserEntity user = givenExistingUser();

            Result<UserEntity> result = service.execute(command(user.getVersion(), "   ", null, null, null));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("displayName");
            verify(userRepository, never()).update(any());
        }

        @Test
        void tooLongBioFailsWithValidationError() {
            UserEntity user = givenExistingUser();
            String longBio = "x".repeat(UserEntity.BIO_MAX_LENGTH + 1);

            Result<UserEntity> result = service.execute(command(user.getVersion(), null, null, longBio, null));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("bio");
            verify(userRepository, never()).update(any());
        }

        @Test
        void tooLongAvatarFailsWithValidationError() {
            UserEntity user = givenExistingUser();
            String longAvatar = "a".repeat(UserEntity.AVATAR_KEY_MAX_LENGTH + 1);

            Result<UserEntity> result = service.execute(command(user.getVersion(), null, null, null, longAvatar));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("avatarKey");
            verify(userRepository, never()).update(any());
        }

        @Test
        void stopsAtTheFirstFailureAndDoesNotApplyLaterFields() {
            UserEntity user = givenExistingUser();

            service.execute(command(user.getVersion(), null, "ab", "new bio", "avatars/new.png"));

            assertThat(user.getBio()).isEqualTo(OLD_BIO);
            assertThat(user.getAvatarKey()).isEqualTo(OLD_AVATAR);
        }

        @Test
        void suspendedUserCannotBeUpdated() {
            UserEntity user = existingUser();
            assertThat(user.suspend(EARLIER).isSuccess()).isTrue();
            assertThat(user.getStatus()).isEqualTo(UserStatusEnum.SUSPENDED);
            when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

            Result<UserEntity> result = service.execute(command(user.getVersion(), "New Name", null, null, null));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(403);
            assertThat(user.getDisplayName()).isEqualTo(OLD_DISPLAY_NAME);
            verify(userRepository, never()).update(any());
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void optimisticLockFailurePropagatesUnchanged() {
            UserEntity user = givenExistingUser();
            OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
            when(userRepository.update(user)).thenThrow(stale);

            assertThatThrownBy(() -> service.execute(command(user.getVersion(), "New Name", null, null, null)))
                    .isSameAs(stale);
        }

        @Test
        void usernameUniqueViolationPropagatesUnchanged() {
            UserEntity user = givenExistingUser();
            DataIntegrityViolationException violation = new DataIntegrityViolationException("uq_users_username");
            when(userRepository.update(user)).thenThrow(violation);

            assertThatThrownBy(() -> service.execute(command(user.getVersion(), null, "taken_name", null, null)))
                    .isSameAs(violation);
        }

        @Test
        void exceptionFromFindPropagatesAndNothingElseHappens() {
            IllegalStateException boom = new IllegalStateException("boom");
            when(userRepository.findById(USER_ID)).thenThrow(boom);

            assertThatThrownBy(() -> service.execute(command(0, "New Name", null, null, null)))
                    .isSameAs(boom)
                    .hasNoCause();
            verify(userRepository, never()).update(any());
            verifyNoInteractions(clock);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(userRepository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = UpdateUserService.class.getMethod("execute", UpdateUserCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}