package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyLoginCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.SignCountStatus;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FinishPasskeyLoginUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.*;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.AssertionIdentity;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.StoredCredential;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.VerifiedAssertion;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinishPasskeyLoginService implements FinishPasskeyLoginUseCase {

    private final WebauthnCeremonyStore ceremonyStore;
    private final WebauthnVerifier verifier;
    private final WebauthnCredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final PasskeyDeviceResolver deviceResolver;
    private final PasskeySessionIssuer sessionIssuer;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<AuthTokensDTO> execute(@NonNull FinishPasskeyLoginCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);

        Optional<WebauthnCeremony> ceremony = ceremonyStore.consume(command.ceremonyId())
                .filter(found -> found.is(WebauthnCeremonyTypeEnum.AUTHENTICATION));
        if (ceremony.isEmpty()) {
            return PasskeyCredentials.invalidLogin();
        }

        AssertionIdentity identity;
        try {
            identity = verifier.readAssertion(command.credentialJson());
        } catch (WebauthnVerificationException ex) {
            return PasskeyCredentials.invalidLogin();
        }

        Optional<WebauthnCredentialEntity> foundCredential = credentialRepository.findActiveByCredentialId(identity.credentialId());
        if (foundCredential.isEmpty()) {
            return PasskeyCredentials.invalidLogin();
        }
        WebauthnCredentialEntity credential = foundCredential.get();

        Optional<UserEntity> foundUser = userRepository.findById(credential.getUserId()).filter(UserEntity::canLogin);
        if (foundUser.isEmpty()) {
            return PasskeyCredentials.invalidLogin();
        }
        UserEntity user = foundUser.get();

        byte[] userHandle = identity.userHandle();
        if (userHandle != null && !Arrays.equals(userHandle, user.getWebauthnUserHandle())) {
            return PasskeyCredentials.invalidLogin();
        }

        byte[] attestationObject = credential.getAttestationObject();
        byte[] clientDataJson = credential.getAttestationClientDataJson();
        if (attestationObject == null || clientDataJson == null) {
            return PasskeyCredentials.invalidLogin();
        }

        VerifiedAssertion verified;
        try {
            verified = verifier.verifyAssertion(
                    command.credentialJson(),
                    ceremony.get().challenge(),
                    new StoredCredential(attestationObject, clientDataJson, credential.getTransports()));
        } catch (WebauthnVerificationException ex) {
            return PasskeyCredentials.invalidLogin();
        }

        long expectedSignCount = credential.getSignCount();
        if (credential.evaluateSignCount(verified.signCount()) == SignCountStatus.CLONE_SUSPECTED) {
            log.warn("Passkey clone suspected: credentialId={}, userId={}, storedSignCount={}, receivedSignCount={}",
                    credential.getId(), user.getId(), expectedSignCount, verified.signCount());
            return PasskeyCredentials.invalidLogin();
        }

        Result<SignCountStatus> assertion = credential.recordAssertion(
                verified.signCount(), verified.userVerified(), verified.backupEligible(), verified.backupState(), now);
        if (assertion.isFailure()) {
            return PasskeyCredentials.invalidLogin();
        }

        boolean recorded = credentialRepository.recordUse(
                credential.getId(),
                expectedSignCount,
                credential.getSignCount(),
                credential.isUvInitialized(),
                credential.isBackupState(),
                now);
        if (!recorded) {
            return PasskeyCredentials.invalidLogin();
        }

        Result<DeviceEntity> device = deviceResolver.resolve(user.getId(), command.device(), now);
        if (device.isFailure()) {
            return Result.failure(device);
        }

        return sessionIssuer.issue(user.getId(), device.requireData().getId(), now);
    }
}