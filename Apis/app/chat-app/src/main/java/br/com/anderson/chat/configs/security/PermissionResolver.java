package br.com.anderson.chat.configs.security;

import java.util.Set;

public interface PermissionResolver {

    Set<String> permissionsOf(Set<String> roleCodes);

    void evict(String roleCode);
}