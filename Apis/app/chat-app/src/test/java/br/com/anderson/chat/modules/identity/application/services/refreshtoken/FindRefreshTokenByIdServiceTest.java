package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.FindRefreshTokenByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.RefreshTokenDTO;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindRefreshTokenByIdServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID TOKEN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final Duration GRACE = Duration.ofSeconds(30);
    private static final RefreshTokenProperties PROPERTIES = new RefreshTokenProperties(
            Duration.ofDays(30), Duration.ofDays(90), GRACE, Duration.ofDays(7), 1000);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private FindRefreshTokenByIdService service;

    @BeforeEach
    void setUp() {
        Clock clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new FindRefreshTokenByIdService(refreshTokenRepository, PROPERTIES, clock);
    }

    private static RefreshTokenEntity token() {
        byte[] hash = new byte[32];
        Arrays.fill(hash, (byte) 1);
        return RefreshTokenEntity.issueNewFamily(
                TOKEN_ID, USER_ID, DEVICE_ID, hash, Duration.ofDays(30), Duration.ofDays(90), NOW.minusDays(1));
    }

    @Test
    void returnsTheDtoWithTheStateCalculatedNow() {
        RefreshTokenEntity token = token();
        when(refreshTokenRepository.findById(TOKEN_ID)).thenReturn(Optional.of(token));

        Result<RefreshTokenDTO> result = service.execute(new FindRefreshTokenByIdCommand(TOKEN_ID));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isEqualTo(RefreshTokenDTO.from(token, NOW, GRACE));
    }

    @Test
    void returnsNotFoundWhenTheTokenDoesNotExist() {
        when(refreshTokenRepository.findById(TOKEN_ID)).thenReturn(Optional.empty());

        Result<RefreshTokenDTO> result = service.execute(new FindRefreshTokenByIdCommand(TOKEN_ID));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(404);
    }

    @Test
    void onlyQueriesById() {
        when(refreshTokenRepository.findById(TOKEN_ID)).thenReturn(Optional.empty());

        service.execute(new FindRefreshTokenByIdCommand(TOKEN_ID));

        verify(refreshTokenRepository).findById(TOKEN_ID);
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    void executeIsReadOnly() throws NoSuchMethodException {
        Method execute = FindRefreshTokenByIdService.class.getMethod("execute", FindRefreshTokenByIdCommand.class);

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
    }
}