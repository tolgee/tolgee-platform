package io.tolgee.model.key

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import io.tolgee.activity.annotation.ActivityEntityDescribingPaths
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
import io.tolgee.activity.propChangesProvider.TagsPropChangesProvider
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import io.tolgee.model.branching.BranchMergeableEntity
import io.tolgee.model.branching.snapshot.KeyMetaSnapshot
import io.tolgee.model.dataImport.ImportKey
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.service.branching.chooseThreeWay
import io.tolgee.service.branching.isConflictingThreeWay
import io.tolgee.service.branching.mergeSetsWithBase
import io.tolgee.util.nullIfEmpty
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.ManyToMany
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.OrderBy
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.validation.constraints.Size
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.Type

@Entity
@EntityListeners(KeyMeta.Companion.KeyMetaListener::class)
@ActivityLoggedEntity
@ActivityEntityDescribingPaths(paths = ["key"])
class KeyMeta(
  @OneToOne
  var key: Key? = null,
  @OneToOne
  var importKey: ImportKey? = null,
) : StandardAuditModel(),
  BranchMergeableEntity<KeyMeta, KeyMetaSnapshot> {
  @OneToMany(mappedBy = "keyMeta")
  @OrderBy("id")
  var comments = mutableListOf<KeyComment>()

  @OneToMany(mappedBy = "keyMeta")
  @OrderBy("id")
  var codeReferences = mutableListOf<KeyCodeReference>()

  @ManyToMany
  @OrderBy("id")
  @ActivityLoggedProp(TagsPropChangesProvider::class)
  @BatchSize(size = 1000)
  var tags: MutableSet<Tag> = mutableSetOf()

  @ActivityLoggedProp
  @Column(columnDefinition = "text")
  @Size(max = DESCRIPTION_MAX_LEN)
  var description: String? = null

  @ActivityLoggedProp
  @Column(columnDefinition = "jsonb")
  @Type(JsonBinaryType::class)
  var custom: MutableMap<String, Any?>? = null

  @ActivityLoggedProp
  @Column(columnDefinition = "jsonb")
  @Type(JsonBinaryType::class)
  var usageContext: List<KeyUsageContextItem>? = null

  fun addComment(
    author: UserAccount,
    ft: KeyComment.() -> Unit,
  ) {
    KeyComment(this, author).apply {
      ft()
      comments.add(this)
    }
  }

  fun addCodeReference(
    author: UserAccount? = null,
    ft: KeyCodeReference.() -> Unit,
  ) {
    KeyCodeReference(this, author).apply {
      ft()
      codeReferences.add(this)
    }
  }

  fun setCustom(
    key: String,
    value: Any?,
  ) {
    val custom =
      custom ?: mutableMapOf<String, Any?>()
        .also {
          custom = it
        }
    custom[key] = value
  }

  companion object {
    const val DESCRIPTION_MAX_LEN = 2000

    class KeyMetaListener {
      @PrePersist
      @PreUpdate
      fun preSave(keyMeta: KeyMeta) {
        if (!(keyMeta.key == null).xor(keyMeta.importKey == null)) {
          throw Exception("Exactly one of key or importKey must be set!")
        }
      }
    }
  }

  override fun resolveKey(): Key? = key

  override fun isModified(oldState: Map<String, Any>): Boolean {
    return oldState["description"] != this.description ||
      oldState["custom"] != this.custom ||
      oldState["usageContext"] != this.usageContext
  }

  override fun hasChanged(snapshot: KeyMetaSnapshot): Boolean {
    val tagNames = this.tags.map { it.name }.toSet()
    return this.description.orEmpty() != snapshot.description.orEmpty() ||
      this.custom != snapshot.custom ||
      this.usageContext != snapshot.usageContext ||
      tagNames != snapshot.tags
  }

  override fun isConflicting(
    source: KeyMeta,
    snapshot: KeyMetaSnapshot,
  ): Boolean {
    val isDescriptionConflicting =
      isConflictingThreeWay(
        source.description.orEmpty(),
        this.description.orEmpty(),
        snapshot.description.orEmpty(),
      )
    if (isDescriptionConflicting) {
      return true
    }
    if (isConflictingThreeWay(source.custom, this.custom, snapshot.custom)) {
      return true
    }
    return isConflictingThreeWay(source.usageContext, this.usageContext, snapshot.usageContext)
  }

  override fun merge(
    source: KeyMeta,
    snapshot: KeyMetaSnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ) {
    this.description = mergeDescription(source, snapshot, resolution)
    this.custom = chooseThreeWay(source.custom, this.custom, snapshot?.custom, resolution)
    this.usageContext = chooseThreeWay(source.usageContext, this.usageContext, snapshot?.usageContext, resolution)

    val snapshotTags = snapshot?.tags?.toSet().orEmpty()
    val sourceTagsByName = source.tags.associateBy { it.name }
    val targetTagsByName = this.tags.associateBy { it.name }
    val sourceTagNames = sourceTagsByName.keys
    val targetTagNames = targetTagsByName.keys
    val finalTagNames = mergeSetsWithBase(snapshotTags, sourceTagNames, targetTagNames)
    val tagsByName = sourceTagsByName + targetTagsByName
    val finalTags = finalTagNames.mapNotNull { tagsByName[it] }.toSet()

    this.tags.clear()
    this.tags.addAll(finalTags)
  }

  private fun mergeDescription(
    source: KeyMeta,
    snapshot: KeyMetaSnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ): String? {
    val merged =
      chooseThreeWay(
        source.description.orEmpty(),
        this.description.orEmpty(),
        snapshot?.description.orEmpty(),
        resolution,
      )
    if (merged == this.description.orEmpty()) return this.description
    return merged?.nullIfEmpty
  }
}
