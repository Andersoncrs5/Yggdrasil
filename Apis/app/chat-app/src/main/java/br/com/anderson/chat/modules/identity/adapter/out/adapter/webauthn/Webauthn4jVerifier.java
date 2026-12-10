package br.com.anderson.chat.modules.identity.adapter.out.adapter.webauthn;

import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerificationException;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.AttestationObjectConverter;
import com.webauthn4j.converter.AttestedCredentialDataConverter;
import com.webauthn4j.converter.CollectedClientDataConverter;
import com.webauthn4j.converter.exception.DataConversionException;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.AuthenticationData;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.AuthenticatorTransport;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.verifier.exception.VerificationException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class Webauthn4jVerifier implements WebauthnVerifier {

    static final int AAGUID_BYTES = 16;
    static final int CREDENTIAL_ID_LENGTH_BYTES = 2;
    static final boolean USER_PRESENCE_REQUIRED = true;

    private final WebAuthnManager webAuthnManager;
    private final List<PublicKeyCredentialParameters> pubKeyCredParams;
    private final Set<Origin> allowedOrigins;
    private final WebauthnProperties properties;
    private final AttestedCredentialDataConverter attestedCredentialDataConverter;
    private final AttestationObjectConverter attestationObjectConverter;
    private final CollectedClientDataConverter collectedClientDataConverter;

    public Webauthn4jVerifier(WebAuthnManager webAuthnManager,
                              @Qualifier("webauthnPublicKeyCredentialParameters") List<PublicKeyCredentialParameters> pubKeyCredParams,
                              @Qualifier("webauthnAllowedOrigins") Set<Origin> allowedOrigins,
                              WebauthnProperties properties) {
        this.webAuthnManager = Objects.requireNonNull(webAuthnManager, "webAuthnManager");
        this.pubKeyCredParams = List.copyOf(pubKeyCredParams);
        this.allowedOrigins = Set.copyOf(allowedOrigins);
        this.properties = Objects.requireNonNull(properties, "properties");
        ObjectConverter objectConverter = new ObjectConverter();
        this.attestedCredentialDataConverter = new AttestedCredentialDataConverter(objectConverter);
        this.attestationObjectConverter = new AttestationObjectConverter(objectConverter);
        this.collectedClientDataConverter = new CollectedClientDataConverter(objectConverter);
    }

    @Override
    public VerifiedRegistration verifyRegistration(String responseJson, byte[] challenge) {
        try {
            RegistrationData data = webAuthnManager.parseRegistrationResponseJSON(responseJson);
            RegistrationParameters parameters = new RegistrationParameters(
                    serverProperty(challenge), pubKeyCredParams, properties.userVerificationRequired(), USER_PRESENCE_REQUIRED);
            webAuthnManager.verify(data, parameters);

            AttestationObject attestationObject = Objects.requireNonNull(data.getAttestationObject(), "attestationObject");
            var authenticatorData = attestationObject.getAuthenticatorData();
            AttestedCredentialData attested = Objects.requireNonNull(
                    authenticatorData.getAttestedCredentialData(), "attestedCredentialData");

            byte[] credentialId = attested.getCredentialId();
            byte[] publicKeyCose = extractPublicKeyCose(attestedCredentialDataConverter.convert(attested), credentialId.length);

            return new VerifiedRegistration(
                    credentialId,
                    publicKeyCose,
                    authenticatorData.getSignCount(),
                    attested.getAaguid().getValue(),
                    attestationObject.getFormat(),
                    Objects.requireNonNull(data.getAttestationObjectBytes(), "attestationObjectBytes"),
                    Objects.requireNonNull(data.getCollectedClientDataBytes(), "collectedClientDataBytes"),
                    toDomainTransports(data.getTransports()),
                    authenticatorData.isFlagUV(),
                    authenticatorData.isFlagBE(),
                    authenticatorData.isFlagBS());
        } catch (DataConversionException | VerificationException | NullPointerException ex) {
            throw new WebauthnVerificationException("Passkey registration could not be verified", ex);
        }
    }

    @Override
    public AssertionIdentity readAssertion(String responseJson) {
        try {
            AuthenticationData data = webAuthnManager.parseAuthenticationResponseJSON(responseJson);
            return new AssertionIdentity(Objects.requireNonNull(data.getCredentialId(), "credentialId"), data.getUserHandle());
        } catch (DataConversionException | NullPointerException ex) {
            throw new WebauthnVerificationException("Passkey assertion could not be read", ex);
        }
    }

    @Override
    public VerifiedAssertion verifyAssertion(String responseJson, byte[] challenge, StoredCredential credential) {
        try {
            AuthenticationData data = webAuthnManager.parseAuthenticationResponseJSON(responseJson);

            CredentialRecordImpl record = new CredentialRecordImpl(
                    attestationObjectConverter.convert(credential.attestationObject()),
                    collectedClientDataConverter.convert(credential.clientDataJson()),
                    null,
                    toWebauthnTransports(credential.transports()));
            record.setCounter(0L);

            AuthenticationParameters parameters = new AuthenticationParameters(
                    serverProperty(challenge), record, null, properties.userVerificationRequired(), USER_PRESENCE_REQUIRED);
            webAuthnManager.verify(data, parameters);

            var authenticatorData = Objects.requireNonNull(data.getAuthenticatorData(), "authenticatorData");
            return new VerifiedAssertion(
                    authenticatorData.getSignCount(),
                    authenticatorData.isFlagUV(),
                    authenticatorData.isFlagBE(),
                    authenticatorData.isFlagBS());
        } catch (DataConversionException | VerificationException | NullPointerException ex) {
            throw new WebauthnVerificationException("Passkey assertion could not be verified", ex);
        }
    }

    private ServerProperty serverProperty(byte[] challenge) {
        return ServerProperty.builder()
                .origins(allowedOrigins)
                .rpId(properties.rpId())
                .challenge(new DefaultChallenge(challenge))
                .build();
    }

    static byte[] extractPublicKeyCose(byte[] attestedCredentialData, int credentialIdLength) {
        int offset = AAGUID_BYTES + CREDENTIAL_ID_LENGTH_BYTES + credentialIdLength;
        if (attestedCredentialData.length <= offset) {
            throw new IllegalStateException("attestedCredentialData has no public key");
        }
        return Arrays.copyOfRange(attestedCredentialData, offset, attestedCredentialData.length);
    }

    private static Set<AuthenticatorTransportEnum> toDomainTransports(Set<AuthenticatorTransport> transports) {
        if (transports == null || transports.isEmpty()) {
            return Set.of();
        }
        return AuthenticatorTransportEnum.fromWebValues(transports.stream()
                .map(AuthenticatorTransport::getValue)
                .toList());
    }

    private static Set<AuthenticatorTransport> toWebauthnTransports(Set<AuthenticatorTransportEnum> transports) {
        return transports.stream()
                .map(AuthenticatorTransportEnum::webValue)
                .map(AuthenticatorTransport::create)
                .collect(Collectors.toUnmodifiableSet());
    }
}