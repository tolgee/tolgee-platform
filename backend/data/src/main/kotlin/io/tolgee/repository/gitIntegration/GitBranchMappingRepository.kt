package io.tolgee.repository.gitIntegration

import io.tolgee.model.gitIntegration.GitBranchMapping
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface GitBranchMappingRepository : JpaRepository<GitBranchMapping, Long> {
  @Query(
    """
    from GitBranchMapping m
      join fetch m.connection c
      left join fetch m.branch
    where m.id = :id and c.id = :connectionId and c.project.id = :projectId
  """,
  )
  fun findByProjectIdAndConnectionIdAndId(
    projectId: Long,
    connectionId: Long,
    id: Long,
  ): GitBranchMapping?
}
