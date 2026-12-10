package br.com.anderson.chat.configs.security.aspects;

import br.com.anderson.chat.configs.security.annotations.MatchMode;
import br.com.anderson.chat.shared.result.Result;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

final class AuthorizationSupport {

    static final String AUTHENTICATION_REQUIRED = "Authentication required";
    static final String ACCESS_DENIED = "Access denied";

    private AuthorizationSupport() {
    }

    static Method resolveMethod(ProceedingJoinPoint joinPoint) {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        Object target = joinPoint.getTarget();
        return target == null ? method : AopUtils.getMostSpecificMethod(method, target.getClass());
    }

    static <A extends Annotation> @Nullable A findAnnotation(Method method, Class<A> type) {
        A onMethod = AnnotatedElementUtils.findMergedAnnotation(method, type);
        if (onMethod != null) {
            return onMethod;
        }
        return AnnotatedElementUtils.findMergedAnnotation(method.getDeclaringClass(), type);
    }

    static Set<String> normalize(String[] values, UnaryOperator<String> normalizer) {
        Set<String> normalized = Arrays.stream(values)
                .map(String::strip)
                .filter(value -> !value.isEmpty())
                .map(normalizer)
                .collect(Collectors.toUnmodifiableSet());
        if (normalized.isEmpty()) {
            throw new IllegalStateException("Authorization annotation must declare at least one value");
        }
        return normalized;
    }

    static boolean matches(Set<String> granted, Set<String> required, MatchMode mode) {
        return switch (mode) {
            case ANY -> required.stream().anyMatch(granted::contains);
            case ALL -> granted.containsAll(required);
        };
    }

    static Object unauthenticated(Method method) {
        if (Result.class.isAssignableFrom(method.getReturnType())) {
            return Result.unauthorized(AUTHENTICATION_REQUIRED);
        }
        throw new AuthenticationCredentialsNotFoundException(AUTHENTICATION_REQUIRED);
    }

    static Object forbidden(Method method) {
        if (Result.class.isAssignableFrom(method.getReturnType())) {
            return Result.forbidden(ACCESS_DENIED);
        }
        throw new AccessDeniedException(ACCESS_DENIED);
    }
}