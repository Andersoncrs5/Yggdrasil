package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.WebauthnCredentialsRecord;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

import java.util.Set;

@Mapper(config = CentralMapperConfig.class)
public interface WebauthnCredentialPersistenceMapper {

    @Mapping(target = "transports", source = "transports", qualifiedByName = "transportsFromDb")
    WebauthnCredentialEntity toEntity(WebauthnCredentialsRecord record);

    @Mapping(target = "transports", source = "transports", qualifiedByName = "transportsToDb")
    void fillRecord(WebauthnCredentialEntity entity, @MappingTarget WebauthnCredentialsRecord record);

    @Named("transportsFromDb")
    default Set<AuthenticatorTransportEnum> transportsFromDb(@Nullable String value) {
        return AuthenticatorTransportEnum.fromDbValue(value);
    }

    @Named("transportsToDb")
    default @Nullable String transportsToDb(@Nullable Set<AuthenticatorTransportEnum> value) {
        return value == null ? null : AuthenticatorTransportEnum.toDbValue(value);
    }
}