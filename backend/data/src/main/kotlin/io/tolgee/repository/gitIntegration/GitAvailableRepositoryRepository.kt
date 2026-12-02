package io.tolgee.repository.gitIntegration

import io.tolgee.model.gitIntegration.GitAvailableRepository
import io.tolgee.model.gitIntegration.GitProvider
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface GitAvailableRepositoryRepository : JpaRepository<GitAvailableRepository, Long> {
  fun findAllByOrganizationIdAndProvider(
    organizationId: Long,
    provider: GitProvider,
  ): List<GitAvailableRepository>

  fun findByOrganizationIdAndProviderAndRepositoryId(
    organizationId: Long,
    provider: GitProvider,
    repositoryId: Long,
  ): GitAvailableRepository?
}
