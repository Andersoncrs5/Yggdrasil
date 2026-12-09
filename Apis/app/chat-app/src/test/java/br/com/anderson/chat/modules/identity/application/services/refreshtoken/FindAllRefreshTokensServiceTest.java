package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.FindAllRefreshTokensCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.filter.RefreshTokenFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.RefreshTokenDTO;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@ExtendWith(MockitoExtension.class)
class FindAllRefreshTokensServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final Duration GRACE = Duration.ofSeconds(30);
    private static final RefreshTokenProperties PROPERTIES = new RefreshTokenProperties(
            Duration.ofDays(30), Duration.ofDays(90), GRACE, Duration.ofDays(7), 1000);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private Page<RefreshTokenEntity> entityPage;
    @Mock
    private Page<RefreshTokenDTO> dtoPage;
    @Captor
    private ArgumentCaptor<Function<RefreshTokenEntity, RefreshTokenDTO>> mapperCaptor;

    private FindAllRefreshTokensService service;
    private RefreshTokenFilterDTO filter;

    @BeforeEach
    void setUp() {
        Clock clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new FindAllRefreshTokensService(refreshTokenRepository, PROPERTIES, clock);
        filter = RefreshTokenFilterDTO.builder().build();
    }

    private static RefreshTokenEntity token() {
        byte[] hash = new byte[32];
        Arrays.fill(hash, (byte) 3);
        return RefreshTokenEntity.issueNewFamily(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), hash,
                Duration.ofDays(30), Duration.ofDays(90), NOW.minusDays(2));
    }

    @Test
    void mapsEveryTokenToADtoUsingTheSameInstant() {
        when(refreshTokenRepository.search(filter)).thenReturn(Result.ok(entityPage));
        doReturn(dtoPage).when(entityPage).map(any());

        Result<Page<RefreshTokenDTO>> result = service.execute(new FindAllRefreshTokensCommand(filter));

        verify(entityPage).map(mapperCaptor.capture());
        RefreshTokenEntity token = token();

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isSameAs(dtoPage);
        assertThat(mapperCaptor.getValue().apply(token)).isEqualTo(RefreshTokenDTO.from(token, NOW, GRACE));
    }

    @Test
    void passesTheFilterUntouchedToTheRepository() {
        when(refreshTokenRepository.search(filter)).thenReturn(Result.ok(entityPage));
        doReturn(dtoPage).when(entityPage).map(any());

        service.execute(new FindAllRefreshTokensCommand(filter));

        verify(refreshTokenRepository).search(filter);
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    void propagatesTheRepositoryFailure() {
        Result<Page<RefreshTokenEntity>> failure = Result.validation(Map.of("sort", List.of("is not sortable")));
        when(refreshTokenRepository.search(filter)).thenReturn(failure);

        Result<Page<RefreshTokenDTO>> result = service.execute(new FindAllRefreshTokensCommand(filter));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(failure.getStatus());
        verifyNoInteractions(entityPage);
    }

    @Test
    void executeIsReadOnly() throws NoSuchMethodException {
        Method execute = FindAllRefreshTokensService.class.getMethod("execute", FindAllRefreshTokensCommand.class);

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isTrue();
    }
}