package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.RolePermissionsRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface RolePermissionPersistenceMapper {

    @Mapping(target = "role", ignore = true)
    @Mapping(target = "permission", ignore = true)
    RolePermissionEntity toEntity(RolePermissionsRecord record);

    void fillRecord(RolePermissionEntity entity, @MappingTarget RolePermissionsRecord record);
}