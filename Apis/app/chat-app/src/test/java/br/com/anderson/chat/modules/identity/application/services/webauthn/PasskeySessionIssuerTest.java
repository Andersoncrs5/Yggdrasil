package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.IssueRefreshTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.IssuedRefreshToken;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.IssueRefreshTokenUseCase;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer.IssuedAccessToken;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class PasskeySessionIssuerTest {

    private static final IssuedRefreshToken REFRESH =
            new IssuedRefreshToken(UUID.randomUUID(), UUID.randomUUID(), "raw-refresh", NOW.plusDays(30));
    private static final IssuedAccessToken ACCESS = new IssuedAccessToken("access.jwt", NOW.plusMinutes(15));

    @Mock
    private IssueRefreshTokenUseCase issueRefreshToken;
    @Mock
    private AccessTokenIssuer accessTokenIssuer;
    @Captor
    private ArgumentCaptor<IssueRefreshTokenCommand> commandCaptor;

    private PasskeySessionIssuer issuer;

    @BeforeEach
    void setUp() {
        issuer = new PasskeySessionIssuer(issueRefreshToken, accessTokenIssuer);
    }

    @Test
    void issuesARefreshTokenForTheUserAndDevice() {
        when(issueRefreshToken.execute(any())).thenReturn(Result.ok(REFRESH));
        when(accessTokenIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(ACCESS);

        issuer.issue(USER_ID, DEVICE_ID, NOW);

        verify(issueRefreshToken).execute(commandCaptor.capture());
        assertThat(commandCaptor.getValue().userId()).isEqualTo(USER_ID);
        assertThat(commandCaptor.getValue().deviceId()).isEqualTo(DEVICE_ID);
    }

    @Test
    void combinesBothTokensIntoABearerResponse() {
        when(issueRefreshToken.execute(any())).thenReturn(Result.ok(REFRESH));
        when(accessTokenIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(ACCESS);

        Result<AuthTokensDTO> result = issuer.issue(USER_ID, DEVICE_ID, NOW);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.requireData()).isEqualTo(new AuthTokensDTO(
                "access.jwt", NOW.plusMinutes(15), "raw-refresh", NOW.plusDays(30), AuthTokensDTO.BEARER));
    }

    @Test
    void issuesTheRefreshTokenBeforeTheAccessToken() {
        when(issueRefreshToken.execute(any())).thenReturn(Result.ok(REFRESH));
        when(accessTokenIssuer.issue(USER_ID, DEVICE_ID, NOW)).thenReturn(ACCESS);

        issuer.issue(USER_ID, DEVICE_ID, NOW);

        InOrder order = inOrder(issueRefreshToken, accessTokenIssuer);
        order.verify(issueRefreshToken).execute(any(IssueRefreshTokenCommand.class));
        order.verify(accessTokenIssuer).issue(USER_ID, DEVICE_ID, NOW);
        verifyNoMoreInteractions(issueRefreshToken, accessTokenIssuer);
    }

    @Test
    void refreshFailureIsPropagatedAndNoAccessTokenIsIssued() {
        when(issueRefreshToken.execute(any())).thenReturn(Result.notFound("Device not found"));

        Result<AuthTokensDTO> result = issuer.issue(USER_ID, DEVICE_ID, NOW);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("Device not found");
        verifyNoInteractions(accessTokenIssuer);
    }

    @Test
    void rejectsNullArgumentsBeforeIssuingAnything() {
        assertThatThrownBy(() -> issuer.issue(null, DEVICE_ID, NOW)).hasMessage("userId");
        assertThatThrownBy(() -> issuer.issue(USER_ID, null, NOW)).hasMessage("deviceId");
        assertThatThrownBy(() -> issuer.issue(USER_ID, DEVICE_ID, null)).hasMessage("now");
        verifyNoInteractions(issueRefreshToken, accessTokenIssuer);
    }
}
