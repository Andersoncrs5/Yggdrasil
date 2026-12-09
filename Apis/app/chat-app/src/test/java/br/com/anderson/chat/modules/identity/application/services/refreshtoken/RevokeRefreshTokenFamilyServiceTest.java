package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.RevokeRefreshTokenFamilyCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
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
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class RevokeRefreshTokenFamilyServiceTest {

    private static final UUID FAMILY_ID = UUID.fromString("00000000-0000-0000-0000-0000000000f1");

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RevokeRefreshTokenFamilyService service;

    @BeforeEach
    void setUp() {
        service = new RevokeRefreshTokenFamilyService(refreshTokenRepository);
    }

    private static RevokeRefreshTokenFamilyCommand command() {
        return new RevokeRefreshTokenFamilyCommand(FAMILY_ID);
    }

    private static RefreshTokenEntity firstTokenOfTheFamily() {
        byte[] hash = new byte[32];
        Arrays.fill(hash, (byte) 5);
        return RefreshTokenEntity.issueNewFamily(
                FAMILY_ID, UUID.randomUUID(), UUID.randomUUID(), hash, Duration.ofDays(30), Duration.ofDays(90),
                OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC));
    }

    @Test
    void returnsHowManyTokensWereRevokedAsAdmin() {
        when(refreshTokenRepository.revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.ADMIN)).thenReturn(3);

        Result<Integer> result = service.execute(command());

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isEqualTo(3);
        verify(refreshTokenRepository, never()).findById(any());
    }

    @Test
    void isIdempotentWhenTheFamilyWasAlreadyRevoked() {
        when(refreshTokenRepository.revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.ADMIN)).thenReturn(0);
        when(refreshTokenRepository.findById(FAMILY_ID)).thenReturn(Optional.of(firstTokenOfTheFamily()));

        Result<Integer> result = service.execute(command());

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isZero();
    }

    @Test
    void returnsNotFoundWhenTheFamilyDoesNotExist() {
        when(refreshTokenRepository.revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.ADMIN)).thenReturn(0);
        when(refreshTokenRepository.findById(FAMILY_ID)).thenReturn(Optional.empty());

        Result<Integer> result = service.execute(command());

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(404);
    }

    @Test
    void revokesBeforeCheckingExistence() {
        when(refreshTokenRepository.revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.ADMIN)).thenReturn(0);
        when(refreshTokenRepository.findById(FAMILY_ID)).thenReturn(Optional.empty());

        service.execute(command());

        InOrder order = inOrder(refreshTokenRepository);
        order.verify(refreshTokenRepository).revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.ADMIN);
        order.verify(refreshTokenRepository).findById(FAMILY_ID);
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    void executeIsTransactional() throws NoSuchMethodException {
        Method execute = RevokeRefreshTokenFamilyService.class.getMethod("execute", RevokeRefreshTokenFamilyCommand.class);

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}