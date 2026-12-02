package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;

import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.UserRolesRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface UserRolePersistenceMapper {

    @Mapping(target = "user", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "grantedByUser", ignore = true)
    UserRoleEntity toEntity(UserRolesRecord record);

    void fillRecord(UserRoleEntity entity, @MappingTarget UserRolesRecord record);
}