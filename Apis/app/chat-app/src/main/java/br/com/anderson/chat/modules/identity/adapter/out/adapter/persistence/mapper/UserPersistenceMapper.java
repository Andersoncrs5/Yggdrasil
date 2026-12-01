package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.mapper;


import br.com.anderson.chat.configs.mapper.CentralMapperConfig;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.persistence.jooq.generated.tables.records.UsersRecord;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface UserPersistenceMapper {

    UserEntity toEntity(UsersRecord record);

    void fillRecord(UserEntity entity, @MappingTarget UsersRecord record);

    default UserStatusEnum toStatus(String value) {
        return UserStatusEnum.fromDbValue(value);
    }

    default String fromStatus(UserStatusEnum status) {
        return status.dbValue();
    }
}