package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@ExtendWith(MockitoExtension.class)
class PurgeExpiredRefreshTokensServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 3, 0, 0, 0, ZoneOffset.UTC);
    private static final Duration RETENTION = Duration.ofDays(7);
    private static final int BATCH_SIZE = 500;
    private static final RefreshTokenProperties PROPERTIES = new RefreshTokenProperties(
            Duration.ofDays(30), Duration.ofDays(90), Duration.ofSeconds(30), RETENTION, BATCH_SIZE);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private Clock clock;
    private PurgeExpiredRefreshTokensService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new PurgeExpiredRefreshTokensService(refreshTokenRepository, PROPERTIES, clock);
    }

    @Test
    void deletesOneBatchOlderThanTheRetention() {
        when(refreshTokenRepository.deleteExpiredBefore(NOW.minus(RETENTION), BATCH_SIZE)).thenReturn(42);

        Result<Integer> result = service.execute();

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isEqualTo(42);
    }

    @Test
    void returnsZeroWhenThereIsNothingToDelete() {
        when(refreshTokenRepository.deleteExpiredBefore(NOW.minus(RETENTION), BATCH_SIZE)).thenReturn(0);

        assertThat(service.execute().requireData()).isZero();
    }

    @Test
    void readsTheClockBeforeDeletingAndCallsTheRepositoryOnce() {
        when(refreshTokenRepository.deleteExpiredBefore(eq(NOW.minus(RETENTION)), anyInt())).thenReturn(1);

        service.execute();

        InOrder order = inOrder(clock, refreshTokenRepository);
        order.verify(clock).instant();
        order.verify(refreshTokenRepository).deleteExpiredBefore(NOW.minus(RETENTION), BATCH_SIZE);
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    void executeIsTransactional() throws NoSuchMethodException {
        Method execute = PurgeExpiredRefreshTokensService.class.getMethod("execute");

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}