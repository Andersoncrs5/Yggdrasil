package br.com.anderson.chat.modules.identity.port.out.webauthn;

import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public interface WebauthnVerifier {

    VerifiedRegistration verifyRegistration(String responseJson, byte[] challenge);

    AssertionIdentity readAssertion(String responseJson);

    VerifiedAssertion verifyAssertion(String responseJson, byte[] challenge, StoredCredential credential);

    record VerifiedRegistration(
            byte[] credentialId,
            byte[] publicKeyCose,
            long signCount,
            @Nullable UUID aaguid,
            String attestationFormat,
            byte[] attestationObject,
            byte[] clientDataJson,
            Set<AuthenticatorTransportEnum> transports,
            boolean userVerified,
            boolean backupEligible,
            boolean backupState
    ) {

        public VerifiedRegistration {
            Objects.requireNonNull(credentialId, "credentialId");
            Objects.requireNonNull(publicKeyCose, "publicKeyCose");
            Objects.requireNonNull(attestationFormat, "attestationFormat");
            Objects.requireNonNull(attestationObject, "attestationObject");
            Objects.requireNonNull(clientDataJson, "clientDataJson");
            transports = Set.copyOf(Objects.requireNonNull(transports, "transports"));
        }

        @Override
        public String toString() {
            return "VerifiedRegistration[format=" + attestationFormat + ", signCount=" + signCount
                    + ", backupEligible=" + backupEligible + ", backupState=" + backupState + "]";
        }
    }

    record AssertionIdentity(byte[] credentialId, byte @Nullable [] userHandle) {

        public AssertionIdentity {
            Objects.requireNonNull(credentialId, "credentialId");
        }

        @Override
        public String toString() {
            return "AssertionIdentity[userHandlePresent=" + (userHandle != null) + "]";
        }
    }

    record StoredCredential(byte[] attestationObject, byte[] clientDataJson, Set<AuthenticatorTransportEnum> transports) {

        public StoredCredential {
            Objects.requireNonNull(attestationObject, "attestationObject");
            Objects.requireNonNull(clientDataJson, "clientDataJson");
            transports = Set.copyOf(Objects.requireNonNull(transports, "transports"));
        }

        @Override
        public String toString() {
            return "StoredCredential[transports=" + transports + "]";
        }
    }

    record VerifiedAssertion(long signCount, boolean userVerified, boolean backupEligible, boolean backupState) {
    }
}