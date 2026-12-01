package io.tolgee

import io.tolgee.component.ActivityHolderProvider
import io.tolgee.model.activity.ActivityRevision
import jakarta.persistence.EntityManager
import org.hibernate.exception.LockAcquisitionException
import org.springframework.stereotype.Component
import java.sql.SQLException
import java.util.concurrent.atomic.AtomicBoolean

@Component
class ActivityTestUtil(
  private val entityManager: EntityManager,
  private val activityHolderProvider: ActivityHolderProvider,
) {
  fun failCommitOnceAfterActivityStored(): AtomicBoolean {
    val failed = AtomicBoolean()
    activityHolderProvider.getActivityHolder().afterActivityFlushed = {
      if (failed.compareAndSet(false, true)) {
        throw LockAcquisitionException("simulated", SQLException("could not serialize access", "40001"))
      }
    }
    return failed
  }

  fun getLastRevision(): ActivityRevision? {
    return entityManager
      .createQuery(
        """
        from ActivityRevision ar left join fetch ar.modifiedEntities order by ar.id desc limit 1
        """.trimMargin(),
        ActivityRevision::class.java,
      ).resultList
      .firstOrNull()
  }

  fun findRevisionsAfter(afterId: Long): List<ActivityRevision> {
    return entityManager
      .createQuery(
        """
        select distinct ar from ActivityRevision ar left join fetch ar.modifiedEntities
          where ar.id > :afterId order by ar.id asc
        """.trimMargin(),
        ActivityRevision::class.java,
      ).setParameter("afterId", afterId)
      .resultList
  }

  fun countRevisionsOfJob(jobId: Long): Long {
    return (
      entityManager
        .createNativeQuery(
          """
          select count(*) from activity_revision ar
          left join tolgee_batch_job_chunk_execution e on e.id = ar.batch_job_chunk_execution_id
          where ar.batch_job_id = :jobId or e.batch_job_id = :jobId
          """,
        ).setParameter("jobId", jobId)
        .singleResult as Number
    ).toLong()
  }
}
