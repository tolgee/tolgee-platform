package io.tolgee.model.branching

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.validation.constraints.Size
import org.hibernate.annotations.ColumnDefault

@Embeddable
data class BranchMergeFilters(
  @Schema(description = "Offer only keys that already exist in the target. New keys are left for a later merge.")
  @Column(name = "existing_keys_only", nullable = false)
  @ColumnDefault("false")
  var existingKeysOnly: Boolean = false,
  @Schema(
    description =
      "Offer a key only when every translation that changed on it is in the Reviewed state. Translations that " +
        "did not change or are disabled do not matter. For a key that the target does not have, all " +
        "translations count and at least one has to be reviewed. Deletions are always offered.",
  )
  @Column(name = "reviewed_only", nullable = false)
  @ColumnDefault("false")
  var reviewedOnly: Boolean = false,
  @Schema(description = "Offer only keys carrying this tag.")
  @Column(name = "tag_filter")
  @field:Size(max = 255)
  var tag: String? = null,
  @Schema(description = "Offer only keys not carrying this tag.")
  @Column(name = "without_tag_filter")
  @field:Size(max = 255)
  var withoutTag: String? = null,
) {
  fun withoutBlankTags() = copy(tag = tag?.ifBlank { null }, withoutTag = withoutTag?.ifBlank { null })
}
