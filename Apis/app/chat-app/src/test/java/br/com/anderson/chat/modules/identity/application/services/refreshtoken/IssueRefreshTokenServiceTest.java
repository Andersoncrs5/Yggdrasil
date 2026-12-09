package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.IssueRefreshTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.IssuedRefreshToken;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.port.out.RefreshTokenGenerator;
import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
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
import org.springframework.dao.DataIntegrityViolationException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class IssueRefreshTokenServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final String RAW_TOKEN = "A".repeat(43);
    private static final Duration TTL = Duration.ofDays(30);
    private static final Duration FAMILY_LIFETIME = Duration.ofDays(90);
    private static final RefreshTokenProperties PROPERTIES = new RefreshTokenProperties(
            TTL, FAMILY_LIFETIME, Duration.ofSeconds(30), Duration.ofDays(7), 1000);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private RefreshTokenGenerator generator;
    @Mock
    private TokenHasher hasher;
    @Captor
    private ArgumentCaptor<RefreshTokenEntity> tokenCaptor;

    private Clock clock;
    private IssueRefreshTokenService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new IssueRefreshTokenService(refreshTokenRepository, generator, hasher, PROPERTIES, clock);
    }

    private static byte[] hash(int seed) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, (byte) seed);
        return bytes;
    }

    private static IssueRefreshTokenCommand command() {
        return new IssueRefreshTokenCommand(USER_ID, DEVICE_ID);
    }

    private void stubGeneration() {
        when(generator.generate()).thenReturn(RAW_TOKEN);
        when(hasher.hash(RAW_TOKEN)).thenReturn(hash(7));
    }

    @Nested
    class Success {

        @BeforeEach
        void stubInsert() {
            stubGeneration();
            when(refreshTokenRepository.insert(any(RefreshTokenEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Test
        void returnsCreatedWithTheRawTokenAndTheSavedData() {
            Result<IssuedRefreshToken> result = service.execute(command());

            verify(refreshTokenRepository).insert(tokenCaptor.capture());
            RefreshTokenEntity inserted = tokenCaptor.getValue();
            IssuedRefreshToken issued = result.requireData();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(issued.id()).isEqualTo(inserted.getId());
            assertThat(issued.familyId()).isEqualTo(inserted.getId());
            assertThat(issued.rawToken()).isEqualTo(RAW_TOKEN);
            assertThat(issued.expiresAt()).isEqualTo(NOW.plus(TTL));
        }

        @Test
        void persistsANewFamilyWithOnlyTheHash() {
            service.execute(command());

            verify(refreshTokenRepository).insert(tokenCaptor.capture());
            RefreshTokenEntity inserted = tokenCaptor.getValue();

            assertThat(inserted.getUserId()).isEqualTo(USER_ID);
            assertThat(inserted.getDeviceId()).isEqualTo(DEVICE_ID);
            assertThat(inserted.getFamilyId()).isEqualTo(inserted.getId());
            assertThat(inserted.getTokenHash()).isEqualTo(hash(7));
            assertThat(inserted.getIssuedAt()).isEqualTo(NOW);
            assertThat(inserted.getExpiresAt()).isEqualTo(NOW.plus(TTL));
            assertThat(inserted.getFamilyExpiresAt()).isEqualTo(NOW.plus(FAMILY_LIFETIME));
            assertThat(inserted.isRotated()).isFalse();
            assertThat(inserted.isRevoked()).isFalse();
        }

        @Test
        void generatesADifferentIdOnEachCall() {
            service.execute(command());
            service.execute(command());

            verify(refreshTokenRepository, org.mockito.Mockito.times(2)).insert(tokenCaptor.capture());
            assertThat(tokenCaptor.getAllValues().get(0).getId())
                    .isNotEqualTo(tokenCaptor.getAllValues().get(1).getId());
        }

        @Test
        void readsTheClockThenGeneratesHashesAndInserts() {
            service.execute(command());

            InOrder order = inOrder(clock, generator, hasher, refreshTokenRepository);
            order.verify(clock).instant();
            order.verify(generator).generate();
            order.verify(hasher).hash(RAW_TOKEN);
            order.verify(refreshTokenRepository).insert(any(RefreshTokenEntity.class));
            verifyNoMoreInteractions(generator, hasher, refreshTokenRepository);
        }
    }

    @Nested
    class Failure {

        @Test
        void propagatesDatabaseErrors() {
            stubGeneration();
            DataIntegrityViolationException error = new DataIntegrityViolationException("fk_refresh_tokens_device");
            when(refreshTokenRepository.insert(any(RefreshTokenEntity.class))).thenThrow(error);

            assertThatThrownBy(() -> service.execute(command())).isSameAs(error);
        }
    }

    @Test
    void executeIsTransactional() throws NoSuchMethodException {
        Method execute = IssueRefreshTokenService.class.getMethod("execute", IssueRefreshTokenCommand.class);

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}