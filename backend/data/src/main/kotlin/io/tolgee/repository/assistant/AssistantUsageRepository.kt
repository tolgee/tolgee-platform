package io.tolgee.repository.assistant

import io.tolgee.model.assistant.AssistantUsage
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface AssistantUsageRepository : JpaRepository<AssistantUsage, Long> {
  fun findByUserAccountIdAndOrganizationIdAndPeriod(
    userId: Long,
    organizationId: Long,
    period: String,
  ): AssistantUsage?
}
