package br.com.anderson.chat.configs.security.aspects;

import br.com.anderson.chat.configs.security.AuthenticatedUser;
import br.com.anderson.chat.configs.security.CurrentUserProvider;
import br.com.anderson.chat.configs.security.PermissionResolver;
import br.com.anderson.chat.configs.security.SecurityConstants;
import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Aspect
@Component
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class PermissionAllowedAspect {

    private final CurrentUserProvider currentUserProvider;
    private final PermissionResolver permissionResolver;

    @Around("@annotation(br.com.anderson.chat.configs.security.annotations.PermissionAllowed)"
            + " || @within(br.com.anderson.chat.configs.security.annotations.PermissionAllowed)")
    public Object authorize(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = AuthorizationSupport.resolveMethod(joinPoint);
        PermissionAllowed annotation = AuthorizationSupport.findAnnotation(method, PermissionAllowed.class);
        if (annotation == null) {
            return joinPoint.proceed();
        }

        Optional<AuthenticatedUser> user = currentUserProvider.current();
        if (user.isEmpty()) {
            return AuthorizationSupport.unauthenticated(method);
        }
        if (user.get().isSuperAdmin()) {
            return joinPoint.proceed();
        }

        Set<String> required = AuthorizationSupport.normalize(annotation.value(), code -> code.toLowerCase(Locale.ROOT));
        Set<String> granted = permissionResolver.permissionsOf(user.get().roles());

        if (granted.contains(SecurityConstants.WILDCARD_PERMISSION)
                || AuthorizationSupport.matches(granted, required, annotation.match())) {
            return joinPoint.proceed();
        }
        return AuthorizationSupport.forbidden(method);
    }
}