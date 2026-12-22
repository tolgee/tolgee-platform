package io.tolgee.model.activity

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.CurrentDateProvider
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.batch.BatchJobChunkExecution
import io.tolgee.model.enums.SystemActor
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.PrePersist
import jakarta.persistence.SequenceGenerator
import jakarta.persistence.Table
import jakarta.persistence.Transient
import org.hibernate.annotations.Type
import org.springframework.beans.factory.ObjectFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Configurable
import java.util.Date

@Entity
@Table(
  indexes = [
    Index(columnList = "projectId"),
    Index(columnList = "authorId"),
    Index(columnList = "timestamp"),
  ],
)
@EntityListeners(ActivityRevision.Companion.ActivityRevisionListener::class)
class ActivityRevision : java.io.Serializable {
  @Id
  @SequenceGenerator(
    name = "activitySequenceGenerator",
    sequenceName = "activity_sequence",
    initialValue = 0,
    allocationSize = 10,
  )
  @GeneratedValue(
    strategy = GenerationType.SEQUENCE,
    generator = "activitySequenceGenerator",
  )
  val id: Long = 0

  @Column(name = "timestamp", nullable = false, updatable = false)
  lateinit var timestamp: Date

  /**
   * We don't want a foreign key, since user could have been deleted
   */
  var authorId: Long? = null

  /**
   * The impersonator, when the change was made through impersonation. Same no-foreign-key reasoning
   * as [authorId].
   */
  var actingAuthorId: Long? = null

  @Column(columnDefinition = "jsonb")
  @Type(JsonBinaryType::class)
  var meta: MutableMap<String, Any?>? = null

  @Enumerated(EnumType.STRING)
  var type: ActivityType? = null

  @Enumerated(EnumType.STRING)
  var systemActor: SystemActor? = null

  /**
   * Project of the change
   */
  var projectId: Long? = null

  var organizationId: Long? = null

  @OneToMany(mappedBy = "activityRevision")
  var describingRelations: MutableList<ActivityDescribingEntity> = mutableListOf()

  @OneToMany(mappedBy = "activityRevision")
  var modifiedEntities: MutableList<ActivityModifiedEntity> = mutableListOf()

  /**
   * For chunked jobs, this field is set for every chunk.
   * When job is running, each chunk has it's own activity revision.
   * When job is finished, all the chunks revisions are merged into one revision and
   * this field is set to null.
   *
   * Instead, [batchJob] is set.
   *
   * AI review chunks write one extra revision per translation in nested transactions, so one
   * execution can have several revisions.
   */
  @ManyToOne(fetch = FetchType.LAZY)
  var batchJobChunkExecution: BatchJobChunkExecution? = null

  @OneToOne(fetch = FetchType.LAZY)
  var batchJob: BatchJob? = null

  /**
   * The instance is created in the Holder by default, but it is not initialized by the interceptor,
   * so projectId and authorId might be null.
   *
   * This flag is set to true when the instance is initialized by the interceptor.
   */
  @Transient
  var isInitializedByInterceptor: Boolean = false

  /**
   * Auto-translation runs for this import even when the project does not auto-translate imported items.
   */
  @Transient
  var autoTranslateImport: Boolean = false

  @Transient
  var cancelledBatchJobExecutionCount: Int? = null

  fun copyForRetry(): ActivityRevision =
    ActivityRevision().also {
      it.type = type
      it.systemActor = systemActor
      it.projectId = projectId
      it.organizationId = organizationId
      it.authorId = authorId
      it.actingAuthorId = actingAuthorId
      it.batchJobChunkExecution = batchJobChunkExecution
      it.autoTranslateImport = autoTranslateImport
    }

  companion object {
    @Configurable
    class ActivityRevisionListener {
      @Autowired
      lateinit var provider: ObjectFactory<CurrentDateProvider>

      @PrePersist
      fun preRemove(activityRevision: ActivityRevision) {
        activityRevision.timestamp = provider.`object`.date
      }
    }
  }
}
