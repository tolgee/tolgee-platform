package io.tolgee.model.translation

import io.tolgee.activity.annotation.ActivityDescribingProp
import io.tolgee.activity.annotation.ActivityEntityDescribingPaths
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
import io.tolgee.activity.propChangesProvider.LabelPropChangesProvider
import io.tolgee.constants.Message
import io.tolgee.constants.MtServiceType
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.Language
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.annotation.DoNotExport
import io.tolgee.model.branching.BranchMergeableEntity
import io.tolgee.model.branching.snapshot.TranslationSnapshot
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.qa.TranslationQaIssue
import io.tolgee.service.branching.chooseThreeWay
import io.tolgee.service.branching.isConflictingThreeWay
import io.tolgee.service.branching.mergeSetsWithBase
import io.tolgee.util.TranslationStatsUtil
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import jakarta.validation.constraints.NotNull
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.ColumnDefault

@Entity
@Table(
  uniqueConstraints = [
    UniqueConstraint(
      columnNames = ["key_id", "language_id"],
      name = "translation_key_language",
    ),
  ],
  indexes = [
    Index(columnList = "key_id"),
    Index(columnList = "language_id"),
  ],
)
@ActivityLoggedEntity
@EntityListeners(Translation.Companion.UpdateStatsListener::class, Translation.Companion.StateListener::class)
@ActivityEntityDescribingPaths(paths = ["key", "language"])
class Translation(
  @Column(columnDefinition = "text")
  @ActivityLoggedProp
  @ActivityDescribingProp
  var text: String? = null,
) : StandardAuditModel(),
  BranchMergeableEntity<Translation, TranslationSnapshot> {
  @ManyToOne(optional = false, fetch = FetchType.LAZY)
  @NotNull
  lateinit var key: Key

  @ManyToOne
  lateinit var language: Language

  @Enumerated
  @ColumnDefault(value = "2")
  @ActivityLoggedProp
  var state: TranslationState = TranslationState.TRANSLATED

  /**
   * Was translated automatically?
   */
  @ColumnDefault("false")
  @ActivityLoggedProp
  var auto: Boolean = false

  /**
   * Which machine translation provider was used to translate this value?
   */
  @Enumerated
  @ActivityLoggedProp
  var mtProvider: MtServiceType? = null

  @OneToMany(mappedBy = "translation", orphanRemoval = true)
  var comments: MutableSet<TranslationComment> = mutableSetOf()

  @OneToMany(mappedBy = "translation", orphanRemoval = true)
  var qaIssues: MutableSet<TranslationQaIssue> = mutableSetOf()

  var wordCount: Int? = null

  var characterCount: Int? = null

  @ActivityLoggedProp
  @ColumnDefault("false")
  var outdated: Boolean = false

  @ColumnDefault("true")
  var qaChecksStale: Boolean = true

  @ManyToMany
  @JoinTable(
    name = "translation_label",
    joinColumns = [JoinColumn(name = "translation_id")],
    inverseJoinColumns = [JoinColumn(name = "label_id")],
  )
  @OrderBy("name ASC")
  @ActivityLoggedProp(LabelPropChangesProvider::class)
  @BatchSize(size = 1000)
  var labels: MutableSet<Label> = mutableSetOf()

  @ActivityLoggedProp
  @DoNotExport
  var promptId: Long? = null

  val isUntranslated: Boolean
    get() = state == TranslationState.UNTRANSLATED

  constructor(text: String? = null, key: Key, language: Language) : this(text) {
    this.key = key
    this.language = language
  }

  fun resetFlags() {
    this.outdated = false
    this.mtProvider = null
    this.auto = false
    this.promptId = null
  }

  fun clear() {
    this.state = TranslationState.UNTRANSLATED
    this.text = null
    this.resetFlags()
  }

  fun isEmpty(): Boolean {
    return this.text.isNullOrEmpty() &&
      !this.outdated &&
      this.mtProvider == null &&
      !this.auto
  }

  fun addLabel(label: Label) {
    labels.add(label)
    label.translations.add(this)
  }

  fun removeLabel(label: Label) {
    labels.remove(label)
    label.translations.remove(this)
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false
    if (!super.equals(other)) return false

    other as Translation

    if (text != other.text) return false
    if (language.id != other.language.id) return false
    if (key.id != other.key.id) return false
    if (state != other.state) return false
    if (auto != other.auto) return false
    if (mtProvider != other.mtProvider) return false
    return outdated == other.outdated
  }

  override fun hashCode(): Int {
    var result = super.hashCode()
    result = 31 * result + (text?.hashCode() ?: 0)
    result = 31 * result + language.id.hashCode()
    result = 31 * result + key.id.hashCode()
    result = 31 * result + state.hashCode()
    result = 31 * result + auto.hashCode()
    result = 31 * result + (mtProvider?.hashCode() ?: 0)
    result = 31 * result + outdated.hashCode()
    return result
  }

  companion object {
    fun differ(
      source: Translation?,
      target: Translation?,
    ): Boolean {
      if (source == null && target == null) {
        return false
      }
      if (source == null || target == null) {
        return true
      }
      return (source.text != target.text)
    }

    class UpdateStatsListener {
      @PrePersist
      @PreUpdate
      fun preSave(translation: Translation) {
        translation.characterCount = TranslationStatsUtil.getCharacterCount(translation.text)
        translation.wordCount = TranslationStatsUtil.getWordCount(translation.text, translation.language.tag)
      }
    }

    class StateListener {
      @PrePersist
      @PreUpdate
      fun preSave(translation: Translation) {
        if (translation.text == "") {
          translation.text = null
        }

        if (!translation.isEmpty() && translation.state == TranslationState.DISABLED) {
          throw BadRequestException(Message.CANNOT_MODIFY_DISABLED_TRANSLATION)
        }

        if (!translation.text.isNullOrEmpty() && translation.state == TranslationState.UNTRANSLATED) {
          translation.state = TranslationState.TRANSLATED
        }
        if (translation.text.isNullOrEmpty() &&
          translation.state != TranslationState.UNTRANSLATED &&
          translation.state != TranslationState.DISABLED
        ) {
          translation.state = TranslationState.UNTRANSLATED
        }
      }
    }
  }

  override fun resolveKey(): Key? = key

  override fun isModified(oldState: Map<String, Any>): Boolean {
    return oldState["text"] != this.text || oldState["state"] != this.state || oldState["labels"] != this.labels
  }

  override fun hasChanged(snapshot: TranslationSnapshot): Boolean {
    if (this.text.orEmpty() != snapshot.value || this.state != snapshot.state) {
      return true
    }
    val labelNames = this.labels.map { it.name }.toSet()
    return labelNames != snapshot.labels
  }

  override fun isConflicting(
    source: Translation,
    snapshot: TranslationSnapshot,
  ): Boolean {
    if (isConflictingThreeWay(source.text.orEmpty(), this.text.orEmpty(), snapshot.value)) {
      return true
    }
    val sameText = source.text.orEmpty() == this.text.orEmpty()
    if (!sameText && !isOneDisabled(source)) return false
    // Both sides typed the same new text, so the baseline state was given to another text.
    if (sameText && snapshot.value != this.text.orEmpty()) return source.state != this.state
    return isConflictingThreeWay(source.state, this.state, snapshot.state)
  }

  override fun merge(
    source: Translation,
    snapshot: TranslationSnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ) {
    val (text, state) = mergeTextAndState(source, snapshot, resolution)
    val textOrStateMoved = text != this.text || state != this.state
    this.text = text
    this.state = state
    if (textOrStateMoved && text.orEmpty() == source.text.orEmpty()) {
      this.outdated = source.outdated
      this.auto = source.auto
      this.mtProvider = source.mtProvider
      this.promptId = source.promptId
    }

    val snapshotLabels = snapshot?.labels?.toSet() ?: emptySet()
    val sourceByName = source.labels.associateBy { it.name }
    val targetByName = this.labels.associateBy { it.name }
    val finalLabels =
      mergeSetsWithBase(snapshotLabels, sourceByName.keys, targetByName.keys)
        .mapNotNull { name -> sourceByName[name] ?: targetByName[name] }
        .toMutableSet()

    this.labels.clear()
    this.labels.addAll(finalLabels)
  }

  private fun mergeTextAndState(
    source: Translation,
    snapshot: TranslationSnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ): Pair<String?, TranslationState> {
    val sourceText = source.text.orEmpty()
    val targetText = this.text.orEmpty()
    val baseText = snapshot?.value.orEmpty()
    if (isOneDisabled(source)) {
      val baseState = snapshot?.state ?: TranslationState.UNTRANSLATED
      val targetSide = targetText to this.state
      val (text, state) =
        chooseThreeWay(sourceText to source.state, targetSide, baseText to baseState, resolution) ?: targetSide
      return text.ifEmpty { null } to state
    }
    if (sourceText == targetText) {
      val baseState = snapshot?.state?.takeIf { snapshot.value == sourceText }
      return this.text to (chooseThreeWay(source.state, this.state, baseState, resolution) ?: this.state)
    }
    // A review is valid only for the text it was done on, so the state always comes from the side of the text.
    val text = chooseThreeWay(sourceText, targetText, baseText, resolution)
    if (text == sourceText) {
      return source.text to source.state
    }
    return this.text to this.state
  }

  private fun isOneDisabled(other: Translation) =
    this.state == TranslationState.DISABLED || other.state == TranslationState.DISABLED
}
