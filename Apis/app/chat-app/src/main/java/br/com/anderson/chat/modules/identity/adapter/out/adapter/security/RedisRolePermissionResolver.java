package br.com.anderson.chat.modules.identity.adapter.out.adapter.security;

import br.com.anderson.chat.configs.security.PermissionResolver;
import br.com.anderson.chat.modules.identity.application.properties.PermissionCacheProperties;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.shared.redis.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisRolePermissionResolver implements PermissionResolver {

    static final String KEY_PREFIX = "role:permissions:";
    static final String EMPTY_MARKER = "__none__";

    private final RedisService redisService;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionCacheProperties properties;

    @Override
    public Set<String> permissionsOf(Set<String> roleCodes) {
        Set<String> permissions = new HashSet<>();
        for (String roleCode : roleCodes) {
            String role = normalize(roleCode);
            Set<String> cached = read(role);
            permissions.addAll(cached != null ? cached : loadAndCache(role));
        }
        permissions.remove(EMPTY_MARKER);
        return Set.copyOf(permissions);
    }

    @Override
    public void evict(String roleCode) {
        String key = key(normalize(roleCode));
        try {
            redisService.delete(key);
        } catch (DataAccessException ex) {
            log.warn("Could not evict permission cache {}: {}", key, ex.getMessage());
        }
    }

    private @Nullable Set<String> read(String role) {
        try {
            Set<String> members = redisService.members(key(role));
            return members.isEmpty() ? null : members;
        } catch (DataAccessException ex) {
            log.warn("Permission cache unavailable for role {}, falling back to database: {}", role, ex.getMessage());
            return null;
        }
    }

    private Set<String> loadAndCache(String role) {
        List<String> codes = rolePermissionRepository.findEffectivePermissionCodesByRoleCode(role);
        List<String> members = codes.isEmpty() ? List.of(EMPTY_MARKER) : codes;
        write(key(role), members);
        return Set.copyOf(codes);
    }

    private void write(String key, List<String> members) {
        try {
            redisService.replaceSet(key, members, properties.ttl());
        } catch (DataAccessException ex) {
            log.warn("Could not write permission cache {}: {}", key, ex.getMessage());
        }
    }

    private static String normalize(String roleCode) {
        return roleCode.strip().toUpperCase(Locale.ROOT);
    }

    private static String key(String role) {
        return KEY_PREFIX + role;
    }
}