package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.PasskeyEnrollmentStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class PasskeyEnrollmentCodesTest {

    private static final byte[] RANDOM = WebauthnTestData.bytes(32, 42);
    private static final String SECRET = Base64.getUrlEncoder().withoutPadding().encodeToString(RANDOM);
    private static final String CODE = USER_ID + "." + SECRET;

    @Mock
    private ChallengeGenerator randomBytes;
    @Mock
    private TokenHasher hasher;
    @Mock
    private PasskeyEnrollmentStore store;
    @Captor
    private ArgumentCaptor<byte[]> hashCaptor;

    private PasskeyEnrollmentCodes codes;

    @BeforeEach
    void setUp() {
        codes = new PasskeyEnrollmentCodes(randomBytes, hasher, store);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void stubRealHashing() {
        when(hasher.hash(anyString())).thenAnswer(invocation -> sha256(invocation.getArgument(0)));
    }

    @Nested
    class Issue {

        @Test
        void returnsTheUserIdAndTheUrlSafeSecretSeparatedByADot() {
            when(randomBytes.generate()).thenReturn(RANDOM);
            stubRealHashing();

            String code = codes.issue(USER_ID);

            assertThat(code).isEqualTo(CODE);
            assertThat(SECRET).doesNotContain("=", "+", "/");
        }

        @Test
        void storesOnlyTheHashOfTheSecretWithTheThirtyMinuteTtl() {
            when(randomBytes.generate()).thenReturn(RANDOM);
            stubRealHashing();

            codes.issue(USER_ID);

            verify(store).save(eq(USER_ID), hashCaptor.capture(), eq(Duration.ofMinutes(30)));
            assertThat(hashCaptor.getValue()).isEqualTo(sha256(SECRET));
            assertThat(PasskeyEnrollmentCodes.TTL).isEqualTo(Duration.ofMinutes(30));
        }

        @Test
        void generatesThenHashesThenStores() {
            when(randomBytes.generate()).thenReturn(RANDOM);
            stubRealHashing();

            codes.issue(USER_ID);

            InOrder order = inOrder(randomBytes, hasher, store);
            order.verify(randomBytes).generate();
            order.verify(hasher).hash(SECRET);
            order.verify(store).save(eq(USER_ID), hashCaptor.capture(), eq(PasskeyEnrollmentCodes.TTL));
            verifyNoMoreInteractions(randomBytes, hasher, store);
        }

        @Test
        void nullUserIdIsRejectedBeforeTouchingAnyCollaborator() {
            assertThatThrownBy(() -> codes.issue(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("userId");
            verifyNoInteractions(randomBytes, hasher, store);
        }
    }

    @Nested
    class Redeem {

        @Test
        void returnsTheUserWhenTheStoredHashMatches() {
            stubRealHashing();
            when(store.consume(USER_ID)).thenReturn(Optional.of(sha256(SECRET)));

            assertThat(codes.redeem(CODE)).contains(USER_ID);
        }

        @Test
        void roundTripsWithWhatIssueStored() {
            when(randomBytes.generate()).thenReturn(RANDOM);
            stubRealHashing();
            String code = codes.issue(USER_ID);
            verify(store).save(eq(USER_ID), hashCaptor.capture(), eq(PasskeyEnrollmentCodes.TTL));
            when(store.consume(USER_ID)).thenReturn(Optional.of(hashCaptor.getValue()));

            assertThat(codes.redeem(code)).contains(USER_ID);
        }

        @Test
        void wrongSecretIsRejected() {
            stubRealHashing();
            when(store.consume(USER_ID)).thenReturn(Optional.of(sha256("another-secret")));

            assertThat(codes.redeem(CODE)).isEmpty();
        }

        @Test
        void missingOrExpiredCodeIsRejectedWithoutHashing() {
            when(store.consume(USER_ID)).thenReturn(Optional.empty());

            assertThat(codes.redeem(CODE)).isEmpty();
            verify(hasher, never()).hash(anyString());
        }

        @Test
        void theCodeIsConsumedEvenWhenItDoesNotMatch() {
            stubRealHashing();
            when(store.consume(USER_ID)).thenReturn(Optional.of(sha256("another-secret")));

            codes.redeem(CODE);

            verify(store).consume(USER_ID);
            verifyNoMoreInteractions(store);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "",
                "no-separator",
                ".secret-without-user",
                "0198f3a2-0000-7000-8000-000000000001.",
                "not-a-uuid.secret"
        })
        void malformedCodesAreRejectedWithoutTouchingTheStore(String malformed) {
            assertThat(codes.redeem(malformed)).isEmpty();
            verifyNoInteractions(store, hasher, randomBytes);
        }

        @Test
        void usesOnlyTheFirstDotAsSeparator() {
            stubRealHashing();
            when(store.consume(USER_ID)).thenReturn(Optional.of(sha256("abc.def")));

            assertThat(codes.redeem(USER_ID + ".abc.def")).contains(USER_ID);
        }

        @Test
        void looksUpOnlyTheUserEncodedInTheCode() {
            UUID other = UUID.randomUUID();
            stubRealHashing();
            when(store.consume(other)).thenReturn(Optional.of(sha256(SECRET)));

            assertThat(codes.redeem(other + "." + SECRET)).contains(other);
            verify(store, never()).consume(USER_ID);
        }

        @Test
        void nullCodeIsRejected() {
            assertThatThrownBy(() -> codes.redeem(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("code");
            verifyNoInteractions(store, hasher);
        }
    }
}
