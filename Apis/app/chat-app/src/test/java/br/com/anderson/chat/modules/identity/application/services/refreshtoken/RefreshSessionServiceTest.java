package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.RefreshSessionCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer.IssuedAccessToken;
import br.com.anderson.chat.modules.identity.port.out.RefreshTokenGenerator;
import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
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
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class RefreshSessionServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final UUID TOKEN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final String RAW_CURRENT = "C".repeat(43);
    private static final String RAW_SUCCESSOR = "S".repeat(43);
    private static final String ACCESS_TOKEN = "header.payload.signature";
    private static final Duration TTL = Duration.ofDays(30);
    private static final Duration FAMILY_LIFETIME = Duration.ofDays(90);
    private static final Duration GRACE = Duration.ofSeconds(30);
    private static final RefreshTokenProperties PROPERTIES = new RefreshTokenProperties(
            TTL, FAMILY_LIFETIME, GRACE, Duration.ofDays(7), 1000);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private RefreshTokenFamilyRevoker familyRevoker;
    @Mock
    private RefreshTokenGenerator generator;
    @Mock
    private TokenHasher hasher;
    @Mock
    private AccessTokenIssuer accessTokenIssuer;
    @Captor
    private ArgumentCaptor<RefreshTokenEntity> successorCaptor;

    private Clock clock;
    private RefreshSessionService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new RefreshSessionService(refreshTokenRepository, userRepository, deviceRepository, familyRevoker,
                generator, hasher, accessTokenIssuer, PROPERTIES, clock);
    }

    private static byte[] hash(int seed) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, (byte) seed);
        return bytes;
    }

    private static RefreshTokenEntity tokenIssuedAt(OffsetDateTime issuedAt) {
        return RefreshTokenEntity.issueNewFamily(TOKEN_ID, USER_ID, DEVICE_ID, hash(1), TTL, FAMILY_LIFETIME, issuedAt);
    }

    private static UserEntity activeUser() {
        return UserEntity.register(USER_ID, "+5586999999999", null, "Anderson", NOW.minusDays(30)).requireData();
    }

    private static DeviceEntity activeDevice(UUID ownerId) {
        return DeviceEntity.register(DEVICE_ID, ownerId, DevicePlatformEnum.ANDROID, "Pixel", "1.0.0",
                NOW.minusDays(30)).requireData();
    }

    private static RefreshSessionCommand command(Optional<String> appVersion) {
        return new RefreshSessionCommand(RAW_CURRENT, appVersion);
    }

    private void stubLookup(RefreshTokenEntity token) {
        when(hasher.hash(RAW_CURRENT)).thenReturn(hash(1));
        when(refreshTokenRepository.findByTokenHash(aryEq(hash(1)))).thenReturn(Optional.of(token));
    }

    private void stubUserAndDevice(UserEntity user, DeviceEntity device) {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
    }

    private void stubSuccessorGeneration() {
        when(generator.generate()).thenReturn(RAW_SUCCESSOR);
        when(hasher.hash(RAW_SUCCESSOR)).thenReturn(hash(2));
    }

    private void stubAccessToken() {
        when(accessTokenIssuer.issue(USER_ID, DEVICE_ID, NOW))
                .thenReturn(new IssuedAccessToken(ACCESS_TOKEN, NOW.plusMinutes(15)));
    }

    private void assertUnauthorized(Result<AuthTokensDTO> result) {
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(401);
    }

    @Nested
    class Success {

        private RefreshTokenEntity current;
        private DeviceEntity device;

        @BeforeEach
        void stub() {
            current = tokenIssuedAt(NOW.minusDays(1));
            device = activeDevice(USER_ID);
            stubLookup(current);
            stubUserAndDevice(activeUser(), device);
            stubSuccessorGeneration();
            when(refreshTokenRepository.rotate(same(current), any(RefreshTokenEntity.class))).thenReturn(true);
            stubAccessToken();
        }

        @Test
        void returnsNewBearerTokens() {
            Result<AuthTokensDTO> result = service.execute(command(Optional.empty()));

            AuthTokensDTO tokens = result.requireData();
            assertThat(result.isSuccess()).isTrue();
            assertThat(tokens.tokenType()).isEqualTo(AuthTokensDTO.BEARER);
            assertThat(tokens.accessToken()).isEqualTo(ACCESS_TOKEN);
            assertThat(tokens.accessTokenExpiresAt()).isEqualTo(NOW.plusMinutes(15));
            assertThat(tokens.refreshToken()).isEqualTo(RAW_SUCCESSOR);
            assertThat(tokens.refreshTokenExpiresAt()).isEqualTo(NOW.plus(TTL));
        }

        @Test
        void rotatesIntoASuccessorOfTheSameFamily() {
            service.execute(command(Optional.empty()));

            verify(refreshTokenRepository).rotate(same(current), successorCaptor.capture());
            RefreshTokenEntity successor = successorCaptor.getValue();

            assertThat(successor.getFamilyId()).isEqualTo(current.getFamilyId());
            assertThat(successor.getTokenHash()).isEqualTo(hash(2));
            assertThat(successor.getExpiresAt()).isEqualTo(NOW.plus(TTL));
            assertThat(successor.getFamilyExpiresAt()).isEqualTo(current.getFamilyExpiresAt());
            assertThat(current.isRotated()).isTrue();
            assertThat(current.getReplacedBy()).isEqualTo(successor.getId());
        }

        @Test
        void recordsLastSeenWithoutAVersionedUpdateWhenTheVersionIsMissing() {
            service.execute(command(Optional.empty()));

            assertThat(device.getLastSeenAt()).isEqualTo(NOW);
            verify(deviceRepository).updateLastSeen(DEVICE_ID, NOW);
            verify(deviceRepository, never()).update(any());
        }

        @Test
        void recordsLastSeenWithoutAVersionedUpdateWhenTheVersionIsTheSame() {
            service.execute(command(Optional.of("1.0.0")));

            assertThat(device.getAppVersion()).isEqualTo("1.0.0");
            verify(deviceRepository).updateLastSeen(DEVICE_ID, NOW);
            verify(deviceRepository, never()).update(any());
        }

        @Test
        void updatesTheDeviceWhenTheAppVersionChanges() {
            service.execute(command(Optional.of("2.0.0")));

            assertThat(device.getAppVersion()).isEqualTo("2.0.0");
            assertThat(device.getLastSeenAt()).isEqualTo(NOW);
            verify(deviceRepository).update(same(device));
            verify(deviceRepository, never()).updateLastSeen(any(), any());
        }

        @Test
        void followsTheExpectedOrder() {
            service.execute(command(Optional.empty()));

            InOrder order = inOrder(clock, hasher, refreshTokenRepository, userRepository, deviceRepository,
                    generator, accessTokenIssuer);
            order.verify(clock).instant();
            order.verify(hasher).hash(RAW_CURRENT);
            order.verify(refreshTokenRepository).findByTokenHash(aryEq(hash(1)));
            order.verify(userRepository).findById(USER_ID);
            order.verify(deviceRepository).findByIdForUpdate(DEVICE_ID);
            order.verify(generator).generate();
            order.verify(hasher).hash(RAW_SUCCESSOR);
            order.verify(refreshTokenRepository).rotate(same(current), any(RefreshTokenEntity.class));
            order.verify(deviceRepository).updateLastSeen(DEVICE_ID, NOW);
            order.verify(accessTokenIssuer).issue(USER_ID, DEVICE_ID, NOW);
            verifyNoMoreInteractions(hasher, refreshTokenRepository, userRepository, deviceRepository,
                    generator, accessTokenIssuer);
            verifyNoInteractions(familyRevoker);
        }
    }

    @Nested
    class TokenState {

        @Test
        void unknownTokenIsUnauthorized() {
            when(hasher.hash(RAW_CURRENT)).thenReturn(hash(1));
            when(refreshTokenRepository.findByTokenHash(aryEq(hash(1)))).thenReturn(Optional.empty());

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoMoreInteractions(refreshTokenRepository);
            verifyNoInteractions(userRepository, deviceRepository, generator, accessTokenIssuer, familyRevoker);
        }

        @Test
        void reusedTokenRevokesTheWholeFamily() {
            RefreshTokenEntity token = tokenIssuedAt(NOW.minusDays(1));
            token.rotate(UUID.randomUUID(), hash(9), TTL, NOW.minusMinutes(5));
            stubLookup(token);
            when(familyRevoker.revokeForReuse(token.getFamilyId())).thenReturn(2);

            assertUnauthorized(service.execute(command(Optional.empty())));

            verify(familyRevoker).revokeForReuse(token.getFamilyId());
            verify(refreshTokenRepository, never()).rotate(any(), any());
            verifyNoInteractions(userRepository, deviceRepository, generator, accessTokenIssuer);
        }

        @Test
        void recentlyRotatedTokenIsUnauthorizedWithoutRevoking() {
            RefreshTokenEntity token = tokenIssuedAt(NOW.minusDays(1));
            token.rotate(UUID.randomUUID(), hash(9), TTL, NOW.minusSeconds(5));
            stubLookup(token);

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(familyRevoker, userRepository, deviceRepository, generator, accessTokenIssuer);
        }

        @Test
        void expiredTokenIsUnauthorized() {
            stubLookup(tokenIssuedAt(NOW.minusDays(31)));

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(familyRevoker, userRepository, deviceRepository, generator, accessTokenIssuer);
        }

        @Test
        void revokedTokenIsUnauthorized() {
            RefreshTokenEntity token = tokenIssuedAt(NOW.minusDays(1));
            token.revoke(RefreshTokenRevokedReasonEnum.LOGOUT, NOW.minusHours(1));
            stubLookup(token);

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(familyRevoker, userRepository, deviceRepository, generator, accessTokenIssuer);
        }
    }

    @Nested
    class UserAndDevice {

        @BeforeEach
        void stubToken() {
            stubLookup(tokenIssuedAt(NOW.minusDays(1)));
        }

        @Test
        void missingUserIsUnauthorized() {
            when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(deviceRepository, generator, accessTokenIssuer);
        }

        @Test
        void userThatCannotLoginIsUnauthorized() {
            UserEntity user = activeUser();
            assertThat(user.delete(NOW.minusHours(1)).isSuccess()).isTrue();
            assertThat(user.canLogin()).isFalse();
            when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(deviceRepository, generator, accessTokenIssuer);
        }

        @Test
        void missingDeviceIsUnauthorized() {
            when(userRepository.findById(USER_ID)).thenReturn(Optional.of(activeUser()));
            when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.empty());

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(generator, accessTokenIssuer);
            verify(refreshTokenRepository, never()).rotate(any(), any());
        }

        @Test
        void revokedDeviceIsUnauthorized() {
            DeviceEntity device = activeDevice(USER_ID);
            device.revoke(NOW.minusHours(1));
            stubUserAndDevice(activeUser(), device);

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(generator, accessTokenIssuer);
            verify(refreshTokenRepository, never()).rotate(any(), any());
        }

        @Test
        void deviceOfAnotherUserIsUnauthorized() {
            stubUserAndDevice(activeUser(), activeDevice(OTHER_USER_ID));

            assertUnauthorized(service.execute(command(Optional.empty())));

            verifyNoInteractions(generator, accessTokenIssuer);
            verify(refreshTokenRepository, never()).rotate(any(), any());
        }
    }

    @Nested
    class Rotation {

        private DeviceEntity device;

        @BeforeEach
        void stub() {
            device = activeDevice(USER_ID);
            stubLookup(tokenIssuedAt(NOW.minusDays(1)));
            stubUserAndDevice(activeUser(), device);
            stubSuccessorGeneration();
        }

        @Test
        void losingTheConcurrentRotationIsUnauthorized() {
            when(refreshTokenRepository.rotate(any(), any())).thenReturn(false);

            assertUnauthorized(service.execute(command(Optional.of("2.0.0"))));

            assertThat(device.getAppVersion()).isEqualTo("1.0.0");
            verify(deviceRepository, never()).update(any());
            verify(deviceRepository, never()).updateLastSeen(any(), any());
            verifyNoInteractions(accessTokenIssuer);
        }

        @Test
        void invalidAppVersionFailsWithoutIssuingTokens() {
            when(refreshTokenRepository.rotate(any(), any())).thenReturn(true);

            Result<AuthTokensDTO> result = service.execute(command(Optional.of("9".repeat(DeviceEntity.APP_VERSION_MAX_LENGTH + 1))));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isNotEqualTo(401);
            verify(deviceRepository, never()).update(any());
            verify(deviceRepository, never()).updateLastSeen(any(), any());
            verify(accessTokenIssuer, never()).issue(any(), any(), any());
            verify(hasher, never()).hash(anyString().equals(RAW_CURRENT) ? RAW_CURRENT : RAW_SUCCESSOR + "x");
        }
    }

    @Test
    void executeIsTransactional() throws NoSuchMethodException {
        Method execute = RefreshSessionService.class.getMethod("execute", RefreshSessionCommand.class);

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}