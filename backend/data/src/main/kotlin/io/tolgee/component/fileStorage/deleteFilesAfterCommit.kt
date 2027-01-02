package io.tolgee.component.fileStorage

import org.slf4j.LoggerFactory
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

private val logger = LoggerFactory.getLogger("io.tolgee.component.fileStorage.deleteFilesAfterCommit")

/**
 * Requires an active transaction. A file that cannot be deleted is logged and stays in the storage.
 */
fun FileStorage.deleteFilesAfterCommit(filePaths: Collection<String>) {
  TransactionSynchronizationManager.registerSynchronization(
    object : TransactionSynchronization {
      override fun afterCommit() {
        filePaths.forEach { filePath ->
          runCatching { deleteFile(filePath) }
            .onFailure { logger.warn("Could not delete file $filePath", it) }
        }
      }
    },
  )
}
