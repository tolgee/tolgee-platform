package io.tolgee.repository.gitIntegration

import io.tolgee.model.gitIntegration.GitAccessToken
import io.tolgee.model.gitIntegration.GitProvider
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.Date

@Repository
@Lazy
interface GitAccessTokenRepository : JpaRepository<GitAccessToken, Long> {
  fun findAllByProjectIdAndProviderOrderByIdDesc(
    projectId: Long,
    provider: GitProvider,
  ): List<GitAccessToken>

  fun findByProjectIdAndId(
    projectId: Long,
    id: Long,
  ): GitAccessToken?

  @Transactional
  @Modifying
  @Query(
    """
    delete from GitAccessToken t
    where t.project.id = :projectId and t.createdAt < :createdBefore
      and not exists (select 1 from GitRepositoryConnection c where c.accessToken = t)
  """,
  )
  fun deleteUnusedCreatedBefore(
    projectId: Long,
    createdBefore: Date,
  )

  @Transactional
  @Modifying
  @Query(
    """
    delete from GitAccessToken t
    where t.project.id = :projectId
      and not exists (select 1 from GitRepositoryConnection c where c.accessToken = t)
  """,
  )
  fun deleteUnused(projectId: Long)
}
