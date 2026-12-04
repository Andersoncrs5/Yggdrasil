package br.com.anderson.chat.shared.persistence.tx;

import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;

@Aspect
@Component
@RequiredArgsConstructor
public class ResultTransactionAspect {

    private final PlatformTransactionManager transactionManager;

    @Around("@annotation(resultTransaction)")
    public Object around(
            ProceedingJoinPoint joinPoint,
            ResultTransaction resultTransaction
    ) throws Throwable {

        DefaultTransactionDefinition definition = new DefaultTransactionDefinition();

        definition.setReadOnly(resultTransaction.readOnly());
        definition.setPropagationBehavior(resultTransaction.propagation().value());
        definition.setIsolationLevel(resultTransaction.isolation().value());
        definition.setTimeout(resultTransaction.timeout());

        TransactionStatus status = transactionManager.getTransaction(definition);

        Object returned;
        try {
            returned = joinPoint.proceed();
        } catch (Throwable ex) {
            rollbackQuietly(status, ex);
            throw ex;
        }

        if (returned instanceof Result<?> result && result.isFailure()) {
            transactionManager.rollback(status);
            return returned;
        }

        transactionManager.commit(status);
        return returned;
    }

    private void rollbackQuietly(TransactionStatus status, Throwable original) {
        try {
            transactionManager.rollback(status);
        } catch (RuntimeException | Error rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}