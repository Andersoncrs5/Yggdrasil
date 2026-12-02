package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.DevicesRecord;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface DevicePersistenceMapper {

    DeviceEntity toEntity(DevicesRecord record);

    void fillRecord(DeviceEntity entity, @MappingTarget DevicesRecord record);

    default @Nullable DevicePlatformEnum toPlatform(@Nullable String value) {
        return value == null ? null : DevicePlatformEnum.fromDbValue(value);
    }

    default @Nullable String fromPlatform(@Nullable DevicePlatformEnum platform) {
        return platform == null ? null : platform.dbValue();
    }

    default @Nullable PushProviderEnum toPushProvider(@Nullable String value) {
        return value == null ? null : PushProviderEnum.fromDbValue(value);
    }

    default @Nullable String fromPushProvider(@Nullable PushProviderEnum provider) {
        return provider == null ? null : provider.dbValue();
    }
}