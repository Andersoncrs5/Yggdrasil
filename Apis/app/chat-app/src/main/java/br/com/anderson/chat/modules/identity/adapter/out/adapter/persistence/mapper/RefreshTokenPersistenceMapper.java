package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.RefreshTokensRecord;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface RefreshTokenPersistenceMapper {

    RefreshTokenEntity toEntity(RefreshTokensRecord record);

    void fillRecord(RefreshTokenEntity entity, @MappingTarget RefreshTokensRecord record);

    default @Nullable RefreshTokenRevokedReasonEnum toRevokedReason(@Nullable String value) {
        return value == null ? null : RefreshTokenRevokedReasonEnum.fromDbValue(value);
    }

    default @Nullable String fromRevokedReason(@Nullable RefreshTokenRevokedReasonEnum reason) {
        return reason == null ? null : reason.dbValue();
    }
}