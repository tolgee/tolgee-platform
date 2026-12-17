package io.tolgee.ee.service.branching

import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.model.branching.Branch
import org.springframework.stereotype.Component

@Component
class LiveKeySignatures(
  private val branchRepository: BranchRepository,
) {
  fun find(
    branch: Branch,
    names: Collection<String>,
  ): Set<KeySignature> =
    names
      .distinct()
      .chunked(NAMES_CHUNK_SIZE)
      .flatMap { branchRepository.findLiveKeySignatures(branch.project.id, branch.id, branch.isDefault, it) }
      .toSet()

  companion object {
    private const val NAMES_CHUNK_SIZE = 10_000
  }
}
