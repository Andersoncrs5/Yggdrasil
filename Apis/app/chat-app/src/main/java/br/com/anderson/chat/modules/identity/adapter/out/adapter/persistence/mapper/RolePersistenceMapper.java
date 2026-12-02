package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.RolesRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface RolePersistenceMapper {

    @Mapping(target = "active", source = "isActive")
    @Mapping(target = "system", source = "isSystem")
    RoleEntity toEntity(RolesRecord record);

    @Mapping(target = "isActive", source = "active")
    @Mapping(target = "isSystem", source = "system")
    void fillRecord(RoleEntity entity, @MappingTarget RolesRecord record);
}