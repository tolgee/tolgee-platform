package io.tolgee.model.key

import io.tolgee.activity.annotation.ActivityDescribingProp
import io.tolgee.activity.annotation.ActivityEntityDescribingPaths
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
import io.tolgee.activity.annotation.ActivityReturnsExistence
import io.tolgee.dtos.PathDTO
import io.tolgee.dtos.SimpleKeyResult
import io.tolgee.events.OnKeyPrePersist
import io.tolgee.events.OnKeyPreRemove
import io.tolgee.model.Project
import io.tolgee.model.SoftDeletable
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMergeableEntity
import io.tolgee.model.branching.snapshot.KeyMetaSnapshot
import io.tolgee.model.branching.snapshot.KeyScreenshotReferenceView
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.branching.snapshot.TranslationSnapshot
import io.tolgee.model.dataImport.WithKeyMeta
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.model.task.TaskKey
import io.tolgee.model.translation.Translation
import io.tolgee.service.branching.chooseThreeWay
import io.tolgee.service.branching.isConflictingThreeWay
import io.tolgee.service.branching.mergeByKey
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.PrePersist
import jakarta.persistence.PreRemove
import jakarta.persistence.Table
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.ColumnDefault
import org.springframework.beans.factory.ObjectFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Configurable
import org.springframework.context.ApplicationEventPublisher
import java.util.Date

@Entity
@ActivityLoggedEntity
@ActivityReturnsExistence
@ActivityEntityDescribingPaths(["namespace"])
@EntityListeners(Key.Companion.KeyListeners::class)
@Table(
  indexes = [
    Index(columnList = "project_id"),
    Index(columnList = "namespace_id"),
    Index(columnList = "branch_id"),
  ],
)
class Key(
  @field:NotBlank
  @field:Size(max = 2000)
  @field:Column(length = 2000)
  @ActivityLoggedProp
  @ActivityDescribingProp
  var name: String = "",
) : StandardAuditModel(),
  WithKeyMeta,
  BranchMergeableEntity<Key, KeySnapshot>,
  SoftDeletable {
  @field:NotNull
  @ManyToOne(optional = false, fetch = FetchType.LAZY)
  lateinit var project: Project

  @ManyToOne
  @ActivityLoggedProp
  var namespace: Namespace? = null

  // Nullable for backward compatibility: NULL represents default branch for legacy data
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "branch_id")
  @ActivityLoggedProp
  var branch: Branch? = null

  @OneToMany(mappedBy = "key")
  var translations: MutableList<Translation> = mutableListOf()

  @OneToMany(mappedBy = "key", orphanRemoval = true)
  var tasks: MutableList<TaskKey> = mutableListOf()

  @OneToOne(mappedBy = "key", fetch = FetchType.LAZY, cascade = [CascadeType.PERSIST])
  override var keyMeta: KeyMeta? = null

  @OneToMany(mappedBy = "key", orphanRemoval = true, cascade = [CascadeType.PERSIST])
  @BatchSize(size = 1000)
  var keyScreenshotReferences: MutableList<KeyScreenshotReference> = mutableListOf()

  @ActivityLoggedProp
  @ColumnDefault("false")
  var isPlural: Boolean = false

  @ActivityLoggedProp
  var pluralArgName: String? = null

  @ActivityLoggedProp
  var maxCharLimit: Int? = null

  @ActivityLoggedProp
  override var deletedAt: Date? = null

  @ManyToOne(fetch = FetchType.LAZY)
  var deletedBy: UserAccount? = null

  constructor(
    name: String,
    project: Project,
    translations: MutableList<Translation> = mutableListOf(),
  ) : this(name) {
    this.project = project
    this.translations = translations
  }

  val path: PathDTO
    get() = PathDTO.fromFullPath(name)

  companion object {
    @Configurable
    class KeyListeners {
      @Autowired
      lateinit var eventPublisherProvider: ObjectFactory<ApplicationEventPublisher>

      @PrePersist
      fun prePersist(key: Key) {
        eventPublisherProvider.`object`.publishEvent(OnKeyPrePersist(source = this, key))
      }

      @PreRemove
      fun preRemove(key: Key) {
        eventPublisherProvider.`object`.publishEvent(OnKeyPreRemove(source = this, key))
      }
    }
  }

  override fun hashCode(): Int {
    return id.hashCode() * name.hashCode()
  }

  fun toSimpleKey(): SimpleKeyResult {
    return SimpleKeyResult(id, name, namespace?.name)
  }

  override fun resolveKey(): Key? = this

  override fun isModified(oldState: Map<String, Any>): Boolean {
    return oldState["isPlural"] != this.isPlural ||
      oldState["pluralArgName"] != this.pluralArgName ||
      oldState["maxCharLimit"] != this.maxCharLimit ||
      oldState["deletedAt"] != this.deletedAt
  }

  override fun hasChanged(snapshot: KeySnapshot): Boolean {
    val changed =
      this.name != snapshot.name ||
        this.namespace?.name != snapshot.namespace ||
        this.isPlural != snapshot.isPlural ||
        this.pluralArgName != snapshot.pluralArgName ||
        this.maxCharLimit != snapshot.maxCharLimit
    if (changed) {
      return true
    }
    if (metaOrEmpty.hasChanged(snapshot.keyMetaSnapshot ?: KeyMetaSnapshot())) {
      return true
    }
    val distinctTranslations = this.translations.distinctBy { it.language.tag }
    val distinctSnapshotTranslations = snapshot.translations.distinctBy { it.language }
    if (distinctTranslations.size != distinctSnapshotTranslations.size) {
      return true
    }
    for (translation in distinctTranslations) {
      val snapshotTranslation =
        distinctSnapshotTranslations.find { it.language == translation.language.tag } ?: return true
      if (translation.hasChanged(snapshotTranslation)) {
        return true
      }
    }
    val screenshotsChanged = this.toScreenshotViews().toSet() != snapshot.screenshotReferences.toSet()
    return screenshotsChanged
  }

  override fun isConflicting(
    source: Key,
    snapshot: KeySnapshot,
  ): Boolean {
    if (isConflictingThreeWay(source.name, this.name, snapshot.name)) {
      return true
    }
    if (isConflictingThreeWay(source.namespace?.name, this.namespace?.name, snapshot.namespace)) {
      return true
    }
    if (isConflictingThreeWay(source.isPlural, this.isPlural, snapshot.isPlural)) {
      return true
    }
    if (isConflictingThreeWay(source.pluralArgName, this.pluralArgName, snapshot.pluralArgName)) {
      return true
    }
    if (isConflictingThreeWay(source.maxCharLimit, this.maxCharLimit, snapshot.maxCharLimit)) {
      return true
    }

    if (metaOrEmpty.isConflicting(source.metaOrEmpty, snapshot.keyMetaSnapshot ?: KeyMetaSnapshot())) {
      return true
    }

    val snapshotTranslations = snapshot.translations.associateBy { it.language }
    val targetTranslations = this.translations.associateBy { it.language.tag }
    val sourceTranslations = source.translations.associateBy { it.language.tag }

    source.translations.forEach { sourceTranslation ->
      val languageTag = sourceTranslation.language.tag
      val targetTranslation = targetTranslations[languageTag] ?: return@forEach
      val snapshotTranslation = snapshotTranslations[languageTag] ?: return@forEach
      if (targetTranslation.isConflicting(sourceTranslation, snapshotTranslation)) {
        return true
      }
    }

    val languagesWithoutBase = sourceTranslations.keys.intersect(targetTranslations.keys) - snapshotTranslations.keys
    for (languageTag in languagesWithoutBase) {
      val sourceTranslation = sourceTranslations[languageTag] ?: continue
      val targetTranslation = targetTranslations[languageTag] ?: continue
      if (sourceTranslation.text != targetTranslation.text || sourceTranslation.state != targetTranslation.state) {
        return true
      }
    }

    return false
  }

  override fun merge(
    source: Key,
    snapshot: KeySnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ) {
    val base = snapshot ?: targetAsBaseline().takeIf { resolution == BranchKeyMergeResolutionType.SOURCE }
    this.isPlural = chooseThreeWay(source.isPlural, this.isPlural, base?.isPlural, resolution) ?: false
    this.pluralArgName = chooseThreeWay(source.pluralArgName, this.pluralArgName, base?.pluralArgName, resolution)
    this.maxCharLimit = chooseThreeWay(source.maxCharLimit, this.maxCharLimit, base?.maxCharLimit, resolution)

    mergeTranslations(source, base, resolution)
    if (source.keyMeta != null || this.keyMeta != null) {
      val meta = this.keyMeta ?: KeyMeta(this).also { this.keyMeta = it }
      meta.merge(source.metaOrEmpty, base?.keyMetaSnapshot, resolution)
    }
    mergeScreenshots(source, base, resolution)
  }

  /**
   * Both branches created the key, so it has no baseline and the user chose the whole source. Everything except the
   * tags, labels and screenshots, which are combined, counts as changed only on the source.
   */
  private fun targetAsBaseline(): KeySnapshot {
    val baseline = KeySnapshot(isPlural = isPlural, pluralArgName = pluralArgName, maxCharLimit = maxCharLimit)
    baseline.translations =
      activeTranslations
        .map { TranslationSnapshot(it.language.tag, it.text.orEmpty(), it.state) }
        .toMutableList()
    baseline.keyMetaSnapshot =
      KeyMetaSnapshot(
        description = keyMeta?.description,
        custom = keyMeta?.custom,
        usageContext = keyMeta?.usageContext,
      )
    return baseline
  }

  private val metaOrEmpty get() = keyMeta ?: KeyMeta()

  /** Translations of a deleted language stay until its asynchronous hard delete. */
  val activeTranslations get() = translations.filter { it.language.deletedAt == null }

  private fun mergeTranslations(
    source: Key,
    snapshot: KeySnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ) {
    val snapshotTranslations = snapshot?.translations?.associateBy { it.language } ?: emptyMap()
    val targetTranslations = this.activeTranslations.associateBy { it.language.tag }
    val textMovedLanguageTags = mutableSetOf<String>()
    val outdatedBefore = this.translations.filter { it.outdated }.map { it.language.tag }

    source.activeTranslations.forEach { sourceTranslation ->
      val languageTag = sourceTranslation.language.tag
      val targetTranslation = targetTranslations[languageTag]
      val translationSnapshot = snapshotTranslations[languageTag]

      if (targetTranslation != null) {
        // Both have it - merge
        val textBefore = targetTranslation.text
        targetTranslation.merge(sourceTranslation, translationSnapshot, resolution)
        if (targetTranslation.text != textBefore) {
          textMovedLanguageTags.add(languageTag)
        }
      } else {
        // Source has it, target doesn't - add if new in source or source wins
        val shouldAdd = translationSnapshot == null || resolution == BranchKeyMergeResolutionType.SOURCE
        if (shouldAdd) {
          val newTranslation =
            Translation(sourceTranslation.text).apply {
              key = this@Key
              language = sourceTranslation.language
              state = sourceTranslation.state
              auto = sourceTranslation.auto
              outdated = sourceTranslation.outdated
              mtProvider = sourceTranslation.mtProvider
            }
          newTranslation.labels.addAll(sourceTranslation.labels)
          this.translations.add(newTranslation)
          if (!newTranslation.text.isNullOrEmpty()) {
            textMovedLanguageTags.add(languageTag)
          }
        }
      }
    }
    mergeOutdated(source, textMovedLanguageTags, outdatedBefore)
  }

  /** A translation is up to date only together with the base text it was written or checked for. */
  private fun mergeOutdated(
    source: Key,
    textMovedLanguageTags: Set<String>,
    outdatedBefore: Collection<String>,
  ) {
    val baseTag = project.baseLanguage?.tag ?: return
    val hasBaseTextOfSource = this.textOf(baseTag) == source.textOf(baseTag)
    val checkedOnSource =
      source.translations
        .filter { !it.outdated }
        .associate { it.language.tag to it.text }
    translations
      .filter { it.language.tag != baseTag && !it.text.isNullOrEmpty() }
      .forEach {
        val tag = it.language.tag
        val textMoved = tag in textMovedLanguageTags
        if (!hasBaseTextOfSource) {
          it.outdated = textMoved || tag in outdatedBefore
          return@forEach
        }
        if (!textMoved && baseTag in textMovedLanguageTags) {
          it.outdated = checkedOnSource[tag] != it.text
        }
      }
  }

  private fun textOf(languageTag: String) = translations.find { it.language.tag == languageTag }?.text.orEmpty()

  private fun mergeScreenshots(
    source: Key,
    snapshot: KeySnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ) {
    val snapshotMap = snapshot?.screenshotReferences?.associateBy { it.screenshotId } ?: emptyMap()
    val sourceMap = source.toScreenshotViews().associateBy { it.screenshotId }
    val targetMap = this.toScreenshotViews().associateBy { it.screenshotId }

    val finalViews = mergeByKey(snapshotMap, sourceMap, targetMap, resolution)

    val targetById = this.keyScreenshotReferences.associateBy { it.screenshot.id }.toMutableMap()
    val sourceById = source.keyScreenshotReferences.associateBy { it.screenshot.id }

    // remove references not present anymore
    this.keyScreenshotReferences.removeIf { it.screenshot.id !in finalViews.keys }

    finalViews.forEach { (id, view) ->
      val existing = targetById[id]
      if (existing != null) {
        existing.positions = view.positions?.toMutableList()
        existing.originalText = view.originalText
      } else {
        val sourceReference = sourceById[id] ?: return@forEach
        val newReference =
          KeyScreenshotReference().apply {
            key = this@Key
            screenshot = sourceReference.screenshot
            positions = view.positions?.toMutableList()
            originalText = view.originalText
          }
        this.keyScreenshotReferences.add(newReference)
      }
    }
  }

  fun toScreenshotViews(): List<KeyScreenshotReferenceView> =
    this.keyScreenshotReferences.map {
      KeyScreenshotReferenceView(
        screenshotId = it.screenshot.id,
        positions = it.positions?.toList(),
        originalText = it.originalText,
      )
    }
}
