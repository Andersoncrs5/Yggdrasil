package br.com.anderson.chat.configs.security.aspects;

import br.com.anderson.chat.configs.security.AuthenticatedUser;
import br.com.anderson.chat.configs.security.CurrentUserProvider;
import br.com.anderson.chat.configs.security.annotations.RoleAllowed;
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
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RoleAllowedAspect {

    private final CurrentUserProvider currentUserProvider;

    @Around("@annotation(br.com.anderson.chat.configs.security.annotations.RoleAllowed)"
            + " || @within(br.com.anderson.chat.configs.security.annotations.RoleAllowed)")
    public Object authorize(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = AuthorizationSupport.resolveMethod(joinPoint);
        RoleAllowed annotation = AuthorizationSupport.findAnnotation(method, RoleAllowed.class);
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

        Set<String> required = AuthorizationSupport.normalize(annotation.value(), role -> role.toUpperCase(Locale.ROOT));
        if (!AuthorizationSupport.matches(user.get().roles(), required, annotation.match())) {
            return AuthorizationSupport.forbidden(method);
        }
        return joinPoint.proceed();
    }
}