package io.tolgee.util

import jakarta.persistence.OptimisticLockException
import org.springframework.dao.CannotAcquireLockException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionTemplate

fun <T> executeInNewTransaction(
  transactionManager: PlatformTransactionManager,
  isolationLevel: Int = TransactionDefinition.ISOLATION_DEFAULT,
  propagationBehavior: Int = TransactionDefinition.PROPAGATION_REQUIRES_NEW,
  readOnly: Boolean = false,
  fn: (ts: TransactionStatus) -> T,
): T {
  val tt = TransactionTemplate(transactionManager)
  tt.propagationBehavior = propagationBehavior
  tt.isolationLevel = isolationLevel
  tt.isReadOnly = readOnly

  return tt.execute { ts ->
    fn(ts)
  }
}

fun <T> executeInNewTransaction(
  transactionManager: PlatformTransactionManager,
  readOnly: Boolean = false,
  fn: (ts: TransactionStatus) -> T,
): T {
  return executeInNewTransaction(
    transactionManager = transactionManager,
    fn = fn,
    propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW,
    readOnly = readOnly,
  )
}

/**
 * [fn] may run several times, in a fresh transaction each time (see [isRetryable]). Anything the rollback does not
 * undo (notifications, events, file storage) belongs after this call returns or in an afterCommit synchronization.
 */
fun <T> executeInNewRepeatableTransaction(
  transactionManager: PlatformTransactionManager,
  propagationBehavior: Int = TransactionDefinition.PROPAGATION_REQUIRES_NEW,
  isolationLevel: Int = TransactionDefinition.ISOLATION_READ_COMMITTED,
  fn: () -> T,
): T =
  tryUntil(
    shouldRetry = { it.isRetryable() },
    exceptionToThrow = { repeats, cause -> RepeatedlyCannotSerializeTransactionException(cause, repeats) },
  ) {
    executeInNewTransaction(
      transactionManager,
      propagationBehavior = propagationBehavior,
      isolationLevel = isolationLevel,
    ) {
      fn()
    }
  }

private fun Exception.isRetryable(): Boolean =
  this is OptimisticLockException || this is CannotAcquireLockException || this is DataIntegrityViolationException

class RepeatedlyCannotSerializeTransactionException(
  cause: Throwable,
  repeats: Int,
) : RepeatedlyThrowingException(cause, repeats)
