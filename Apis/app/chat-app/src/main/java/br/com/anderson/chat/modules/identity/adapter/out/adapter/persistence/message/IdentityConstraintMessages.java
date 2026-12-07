package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.message;

import br.com.anderson.chat.shared.database.ConstraintMessages;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class IdentityConstraintMessages implements ConstraintMessages {

    private static final Map<String, String> MESSAGES = Map.of(
            "uq_users_phone", "Phone already registered",
            "uq_users_email", "Email already registered",
            "uq_users_username", "Username already taken",
            "uq_roles_code", "Role code already exists",
            "uq_permissions_code", "Permission code already exists",
            "uq_user_roles_pair", "User already has this role",
            "uq_role_permissions_pair", "Role already has this permission",
            "uq_webauthn_credentials_credential_id", "Credential already registered");

    @Override
    public Map<String, String> messages() {
        return MESSAGES;
    }
}