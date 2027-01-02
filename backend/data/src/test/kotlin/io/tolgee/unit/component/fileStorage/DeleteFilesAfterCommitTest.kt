package io.tolgee.unit.component.fileStorage

import io.tolgee.component.fileStorage.FileStorage
import io.tolgee.component.fileStorage.deleteFilesAfterCommit
import io.tolgee.exceptions.FileStoreException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionSynchronizationUtils

class DeleteFilesAfterCommitTest {
  @BeforeEach
  fun setup() = TransactionSynchronizationManager.initSynchronization()

  @AfterEach
  fun cleanup() = TransactionSynchronizationManager.clearSynchronization()

  @Test
  fun `a file that cannot be deleted does not stop the others`() {
    val fileStorage =
      mock<FileStorage> { on { deleteFile("broken") } doThrow FileStoreException("Can not delete", "broken") }

    fileStorage.deleteFilesAfterCommit(listOf("broken", "other"))
    verify(fileStorage, never()).deleteFile(any())

    TransactionSynchronizationUtils.triggerAfterCommit()
    verify(fileStorage).deleteFile("other")
  }
}
