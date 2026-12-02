package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.PermissionsRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface PermissionPersistenceMapper {

    @Mapping(target = "active", source = "isActive")
    @Mapping(target = "system", source = "isSystem")
    PermissionEntity toEntity(PermissionsRecord record);

    @Mapping(target = "isActive", source = "active")
    @Mapping(target = "isSystem", source = "system")
    void fillRecord(PermissionEntity entity, @MappingTarget PermissionsRecord record);
}