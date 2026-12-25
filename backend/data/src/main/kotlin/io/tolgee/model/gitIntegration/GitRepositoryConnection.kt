package io.tolgee.model.gitIntegration

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import io.tolgee.activity.annotation.ActivityDescribingProp
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
import io.tolgee.dtos.IExportParams
import io.tolgee.formats.ExportFormat
import io.tolgee.formats.ExportMessageFormat
import io.tolgee.model.Project
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.enums.TranslationState
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.Transient
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.Type

@Entity
@ActivityLoggedEntity
@Table(
  indexes = [
    Index(columnList = "project_id"),
  ],
)
class GitRepositoryConnection(
  @ManyToOne(fetch = FetchType.LAZY)
  var project: Project,
) : StandardAuditModel(),
  IExportParams {
  @Enumerated(EnumType.STRING)
  var provider: GitProvider = GitProvider.GITHUB

  var installationId: Long = 0

  /** Set for a provider that is reached with an access token. */
  @ManyToOne(fetch = FetchType.LAZY)
  var accessToken: GitAccessToken? = null

  var repositoryId: Long = 0

  /**
   * Tells the connections of one repository in a project apart, so each has a Tolgee branch of
   * its own. The first one has 0.
   */
  @ColumnDefault("0")
  var headNumber: Int = 0

  @ActivityLoggedProp
  @ActivityDescribingProp
  var repositoryFullName: String = ""

  @ActivityLoggedProp
  var commitMessage: String = ""

  @Enumerated(EnumType.STRING)
  @ColumnDefault("'MANUAL'")
  @ActivityLoggedProp
  var pushSchedule: GitPushSchedule = GitPushSchedule.MANUAL

  @Enumerated(EnumType.STRING)
  @ColumnDefault("'ALL'")
  @ActivityLoggedProp
  var pushKeys: GitPushKeys = GitPushKeys.ALL

  @OneToMany(mappedBy = "connection", orphanRemoval = true)
  var branches: MutableList<GitBranchMapping> = mutableListOf()

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  @ActivityLoggedProp
  override var languages: Set<String>? = null

  @Enumerated(EnumType.STRING)
  @ActivityLoggedProp
  override var format: ExportFormat = ExportFormat.JSON

  @ActivityLoggedProp
  override var structureDelimiter: Char? = '.'

  @ColumnDefault("false")
  @ActivityLoggedProp
  override var supportArrays: Boolean = false

  @ActivityLoggedProp
  override var filterTag: String? = null

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  @ActivityLoggedProp
  override var filterTagIn: List<String>? = null

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  @ActivityLoggedProp
  override var filterTagNotIn: List<String>? = null

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  @ActivityLoggedProp
  override var filterState: List<TranslationState>? =
    listOf(
      TranslationState.TRANSLATED,
      TranslationState.REVIEWED,
    )

  @ActivityLoggedProp
  override var fileStructureTemplate: String? = null

  // The branch to export belongs to a GitBranchMapping; whoever exports sets it on a copy of these params.
  @get:Transient
  override var filterBranch: String?
    get() = null
    set(value) {}

  // Export settings the Git integration does not offer. They are not stored and keep the export's defaults.
  @get:Transient
  override var filterKeyId: List<Long>?
    get() = null
    set(value) {}

  @get:Transient
  override var filterKeyIdNot: List<Long>?
    get() = null
    set(value) {}

  @get:Transient
  override var filterKeyPrefix: String?
    get() = null
    set(value) {}

  @get:Transient
  override var filterNamespace: List<String?>?
    get() = null
    set(value) {}

  @get:Transient
  override var messageFormat: ExportMessageFormat?
    get() = null
    set(value) {}

  @get:Transient
  override var escapeHtml: Boolean?
    get() = false
    set(value) {}
}
