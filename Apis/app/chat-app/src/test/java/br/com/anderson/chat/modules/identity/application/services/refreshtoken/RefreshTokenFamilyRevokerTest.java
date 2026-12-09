package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Propagation;

import java.lang.reflect.Method;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class RefreshTokenFamilyRevokerTest {

    private static final UUID FAMILY_ID = UUID.fromString("00000000-0000-0000-0000-0000000000f1");

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenFamilyRevoker revoker;

    @Test
    void revokesTheFamilyAsReuseDetected() {
        when(refreshTokenRepository.revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.REUSE_DETECTED)).thenReturn(2);

        int revoked = revoker.revokeForReuse(FAMILY_ID);

        assertThat(revoked).isEqualTo(2);
        verify(refreshTokenRepository).revokeFamily(FAMILY_ID, RefreshTokenRevokedReasonEnum.REUSE_DETECTED);
        verifyNoMoreInteractions(refreshTokenRepository);
    }

    @Test
    void runsInItsOwnTransactionSoTheOuterRollbackDoesNotUndoIt() throws NoSuchMethodException {
        Method method = RefreshTokenFamilyRevoker.class.getMethod("revokeForReuse", UUID.class);
        ResultTransaction annotation = method.getAnnotation(ResultTransaction.class);

        assertThat(annotation).isNotNull();
        assertThat(annotation.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(annotation.readOnly()).isFalse();
    }
}