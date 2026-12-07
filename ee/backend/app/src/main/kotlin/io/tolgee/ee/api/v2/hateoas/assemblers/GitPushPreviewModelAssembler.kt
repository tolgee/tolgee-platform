package io.tolgee.ee.api.v2.hateoas.assemblers

import io.tolgee.ee.service.gitIntegration.GitPlannedFile
import io.tolgee.hateoas.ee.gitIntegration.GitPreviewFileModel
import io.tolgee.hateoas.ee.gitIntegration.GitPushPreviewModel
import org.springframework.stereotype.Component

@Component
class GitPushPreviewModelAssembler {
  fun toModel(files: List<GitPlannedFile>): GitPushPreviewModel {
    return GitPushPreviewModel(files.map { toFileModel(it) })
  }

  private fun toFileModel(file: GitPlannedFile): GitPreviewFileModel {
    val tooLarge = isTooLarge(file.before) || isTooLarge(file.after)
    return GitPreviewFileModel(
      path = file.path,
      before = file.before.takeUnless { tooLarge },
      after = file.after.takeUnless { tooLarge },
      tooLarge = tooLarge,
      changedKeys = file.changedKeys,
      addedKeys = file.addedKeys,
    )
  }

  private fun isTooLarge(content: String?): Boolean {
    return content != null && content.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES
  }

  companion object {
    private const val MAX_FILE_BYTES = 500_000
  }
}
