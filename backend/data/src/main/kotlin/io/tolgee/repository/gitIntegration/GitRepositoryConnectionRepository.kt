package io.tolgee.repository.gitIntegration

import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface GitRepositoryConnectionRepository : JpaRepository<GitRepositoryConnection, Long> {
  @Query(
    """
    select distinct c from GitRepositoryConnection c
      left join fetch c.branches b
      left join fetch b.branch
    where c.project.id = :projectId
    order by c.id
  """,
  )
  fun findAllByProjectId(projectId: Long): List<GitRepositoryConnection>

  @Query(
    """
    from GitRepositoryConnection c
      left join fetch c.branches b
      left join fetch b.branch
    where c.project.id = :projectId and c.id = :id
  """,
  )
  fun findByProjectIdAndId(
    projectId: Long,
    id: Long,
  ): GitRepositoryConnection?

  fun findAllByAccessTokenId(accessTokenId: Long): List<GitRepositoryConnection>

  @Query(
    """
    select distinct c from GitRepositoryConnection c
      left join fetch c.branches
    where c.project.organizationOwner.id = :organizationId
      and c.provider = :provider and c.repositoryId in :repositoryIds
  """,
  )
  fun findAllByOrganizationIdAndRepositoryIdIn(
    organizationId: Long,
    provider: GitProvider,
    repositoryIds: Collection<Long>,
  ): List<GitRepositoryConnection>
}
