package io.tolgee.mcp.tools

import com.fasterxml.jackson.annotation.JsonUnwrapped
import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.batch.data.BatchJobType
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.TranslationSuggestionState
import org.springframework.data.domain.Page

data class Paged<T>(
  @Schema(description = "The items of this page") val items: List<T>,
  @Schema(description = "Number of this page, 0-based") val page: Int,
  @Schema(description = "Number of pages") val totalPages: Int,
  @Schema(description = "Number of items on all pages") val totalItems: Long,
)

fun <T : Any, R> pagedResponse(
  page: Page<T>,
  mapper: (T) -> R,
): Paged<R> = Paged(page.content.map(mapper), page.number, page.totalPages, page.totalElements)

data class KeyRef(
  @Schema(description = "Name of the key") val keyName: String,
  @Schema(description = "Namespace of the key, null when it has none") val namespace: String?,
)

data class KeyIdentity(
  @Schema(description = "ID of the key") val keyId: Long,
  @Schema(description = "Name of the key") val keyName: String,
  @Schema(description = "Namespace of the key, null when it has none") val namespace: String?,
)

data class ListedKey(
  @JsonUnwrapped val key: KeyIdentity,
  @Schema(description = "Tags of the key") val tags: List<String>,
)

data class FoundKey(
  @JsonUnwrapped val key: KeyIdentity,
  @Schema(description = "Text in the base language, null when not translated") val baseTranslation: String?,
  @Schema(description = "Text in the language given in languageTag, null without languageTag or when not translated")
  val translation: String?,
  @Schema(description = "Tags of the key") val tags: List<String>,
)

data class CreatedKeys(
  @Schema(description = "Whether any key was created") val created: Boolean,
  @Schema(description = "Number of keys created") val keyCount: Int,
  @Schema(description = "The keys created") val createdKeys: List<KeyRef>,
  @Schema(description = "Keys that already existed and were left as they are") val skippedExistingKeys: List<KeyRef>,
)

data class UsageContextEntry(
  @Schema(description = "Name of the UI component (or other place in the app) that shows the text")
  val component: String,
  @Schema(description = "What the text is for in that component") val description: String,
)

data class KeyDetail(
  @JsonUnwrapped val key: KeyIdentity,
  @Schema(description = "Description / developer context of the key") val description: String?,
  @Schema(description = "Where the key is used: the UI components showing it and what the text is for in each")
  val usageContext: List<UsageContextEntry>?,
  @Schema(description = "Tags of the key, sorted") val tags: List<String>,
  @Schema(description = "Custom metadata stored on the key, a free-form JSON object") val custom: Map<String, Any?>?,
  @Schema(description = "Whether the key is a plural") val isPlural: Boolean,
  @Schema(description = "Name of the plural argument") val pluralArgName: String?,
  @Schema(description = "Maximum number of characters of a translation, null when not limited")
  val maxCharLimit: Int?,
)

data class DisabledLanguages(
  @Schema(description = "Tags of the languages the key is now disabled in") val disabledLanguages: List<String>,
)

data class RestoredKey(
  @Schema(description = "Always true") val restored: Boolean,
  @Schema(description = "ID of the restored key") val keyId: Long,
)

data class DeletedKeys(
  @Schema(description = "Always true") val deleted: Boolean,
  @Schema(description = "Number of keys moved to the trash") val keyCount: Int,
)

data class ProjectResult(
  @Schema(description = "ID of the project") val id: Long,
  @Schema(description = "Name of the project") val name: String,
  @Schema(description = "Slug of the project") val slug: String?,
  @Schema(description = "Description of the project") val description: String?,
)

data class ListedProject(
  @JsonUnwrapped val project: ProjectResult,
  @Schema(description = "ID of the organization that owns the project") val organizationOwnerId: Long,
  @Schema(description = "Name of the organization that owns the project") val organizationOwnerName: String,
  @Schema(description = "Slug of the organization that owns the project") val organizationOwnerSlug: String,
  @Schema(description = "Whether the project uses namespaces") val useNamespaces: Boolean,
  @Schema(description = "Whether the project uses branching") val useBranching: Boolean,
)

data class ProjectLanguage(
  @Schema(description = "Language tag (e.g. 'de')") val tag: String,
  @Schema(description = "Display name of the language") val name: String,
  @Schema(description = "Whether it is the base language") val base: Boolean,
)

data class ProjectSetup(
  @JsonUnwrapped val project: ProjectResult,
  @Schema(description = "Tag of the base language") val baseLanguageTag: String?,
  @Schema(description = "The languages of the project") val languages: List<ProjectLanguage>,
  @Schema(description = "Whether the project uses namespaces") val useNamespaces: Boolean,
  @Schema(description = "Whether the project uses branching") val useBranching: Boolean,
  @Schema(description = "Whether translation suggestions are ENABLED or DISABLED") val suggestionsMode: SuggestionsMode,
  @Schema(description = "Which translations are protected from direct changes")
  val translationProtection: TranslationProtection,
  @Schema(description = "Optional features the server offers for the project (e.g. BRANCHING)")
  val enabledFeatures: List<String>,
  @Schema(description = "Permission scopes the current credential has in the project, sorted")
  val scopes: List<String>,
)

data class LanguageStatistics(
  @Schema(description = "Tag of the language") val languageTag: String?,
  @Schema(description = "Name of the language") val languageName: String?,
  @Schema(description = "Keys translated and not yet reviewed") val translatedKeys: Long,
  @Schema(description = "Keys with a reviewed translation") val reviewedKeys: Long,
  @Schema(description = "Keys without a translation") val untranslatedKeys: Long,
  @Schema(description = "Share of translatedKeys in all keys, in percent") val translatedKeysPercentage: Double,
  @Schema(description = "Share of reviewedKeys in all keys, in percent") val reviewedKeysPercentage: Double,
  @Schema(description = "Share of untranslatedKeys in all keys, in percent") val untranslatedKeysPercentage: Double,
  @Schema(description = "Base language words of the translated keys") val translatedWords: Long,
  @Schema(description = "Base language words of the reviewed keys") val reviewedWords: Long,
  @Schema(description = "Base language words of the untranslated keys") val untranslatedWords: Long,
  @Schema(description = "Share of translatedWords in all words, in percent") val translatedWordsPercentage: Double,
  @Schema(description = "Share of reviewedWords in all words, in percent") val reviewedWordsPercentage: Double,
  @Schema(description = "Share of untranslatedWords in all words, in percent") val untranslatedWordsPercentage: Double,
)

data class ProjectLanguageStatistics(
  @Schema(description = "One entry per language of the project") val items: List<LanguageStatistics>,
)

data class LanguageResult(
  @Schema(description = "ID of the language") val id: Long,
  @Schema(description = "Display name of the language") val name: String,
  @Schema(description = "Language tag (e.g. 'de')") val tag: String,
  @Schema(description = "Native name of the language") val originalName: String?,
  @Schema(description = "Flag emoji of the language") val flagEmoji: String?,
)

data class ListedLanguage(
  @JsonUnwrapped val language: LanguageResult,
  @Schema(description = "Whether it is the base language of the project") val base: Boolean,
)

data class NamespaceResult(
  @Schema(description = "ID of the namespace") val id: Long,
  @Schema(description = "Name of the namespace") val name: String,
)

data class TagResult(
  @Schema(description = "ID of the tag") val id: Long,
  @Schema(description = "Name of the tag") val name: String,
)

data class TaggedKeys(
  @Schema(description = "Always true") val tagged: Boolean,
  @Schema(description = "Number of keys given") val keyCount: Int,
  @Schema(description = "The tags given") val tags: List<String>,
)

data class UntaggedKeys(
  @Schema(description = "Always true") val untagged: Boolean,
  @Schema(description = "Number of keys given") val keyCount: Int,
  @Schema(description = "The tags given") val tags: List<String>,
)

data class StartedBatchJob(
  @Schema(description = "ID of the batch job, for get_batch_job_status") val jobId: Long,
  @Schema(description = "Status of the job") val status: BatchJobStatus,
  @Schema(description = "Type of the job") val type: BatchJobType,
  @Schema(description = "Number of items the job processes") val totalItems: Int,
)

data class BatchJobProgress(
  @Schema(description = "ID of the batch job, for get_batch_job_status") val jobId: Long,
  @Schema(description = "Status of the job") val status: BatchJobStatus,
  @Schema(description = "Type of the job") val type: BatchJobType,
  @Schema(description = "Number of items processed so far") val progress: Int,
  @Schema(description = "Number of items the job processes") val totalItems: Int,
  @Schema(
    description = "Error code of a failed job, null when the job did not fail or failed without a known code",
  ) val errorMessage: String?,
)

data class StoredKeyRelations(
  @Schema(description = "Always true") val stored: Boolean,
  @Schema(description = "Number of keys in the stored groups") val keyCount: Int,
)

data class BranchResult(
  @Schema(description = "ID of the branch") val id: Long,
  @Schema(description = "Name of the branch") val name: String,
  @Schema(description = "Whether it is the default branch of the project") val isDefault: Boolean,
  @Schema(description = "Whether the branch is protected from direct changes") val isProtected: Boolean,
)

data class DeletedBranch(
  @Schema(description = "Always true") val deleted: Boolean,
)

data class BranchMergeSummary(
  @Schema(description = "Name of the branch the changes are merged into") val targetBranch: String,
  @Schema(description = "Number of keys added to the target branch") val addedKeys: Long,
  @Schema(description = "Number of keys updated in the target branch, without conflicts") val updatedKeys: Long,
  @Schema(description = "Number of keys deleted from the target branch") val deletedKeys: Long,
  @Schema(description = "Number of conflicts with a chosen resolution") val resolvedConflicts: Long,
)

data class BranchMergeTranslation(
  @Schema(description = "Tag of the language") val languageTag: String,
  @Schema(description = "Text in the merged branch, null when not translated") val sourceText: String?,
  @Schema(description = "Current text in the target branch, null when not translated") val targetText: String?,
  @Schema(
    description = "Text in the target branch after the merge, null when there is none or the conflict is unresolved",
  )
  val mergedText: String?,
)

data class BranchMergeChangeResult(
  @Schema(description = "ID of the change. resolve_branch_merge_conflicts takes the IDs of conflicts")
  val changeId: Long,
  @Schema(description = "What the merge does with the key in the target branch") val type: BranchKeyMergeChangeType,
  @Schema(description = "Name of the key") val keyName: String,
  @Schema(description = "Namespace of the key, null when it has none") val namespace: String?,
  @Schema(
    description =
      "Which side wins where both branches changed the same thing: SOURCE is the merged branch, TARGET the " +
        "target branch, but an emptied text never wins over a changed one. Null only for an unresolved conflict",
  )
  val resolution: BranchKeyMergeResolutionType?,
  @Schema(description = "Description of the key in the merged branch") val sourceDescription: String?,
  @Schema(description = "Description of the key in the target branch") val targetDescription: String?,
  @Schema(
    description =
      "The translations whose text differs, in the languages you may view. Empty when only translation states, " +
        "labels, other properties of the key or other languages differ",
  )
  val translations: List<BranchMergeTranslation>,
)

data class BranchMergePreview(
  @JsonUnwrapped val summary: BranchMergeSummary,
  @Schema(description = "Number of conflicts to resolve before the merge") val unresolvedConflicts: Long,
  @Schema(description = "Number of unfinished tasks in the branch. merge_branch with deleteBranch cancels them")
  val uncompletedTasks: Long,
  @JsonUnwrapped val changes: Paged<BranchMergeChangeResult>,
)

data class ResolvedBranchMergeConflicts(
  @Schema(description = "Number of conflicts still to resolve before the merge") val unresolvedConflicts: Long,
)

data class MergedBranch(
  @Schema(description = "Always true") val merged: Boolean,
  @JsonUnwrapped val summary: BranchMergeSummary,
)

data class ImageUploadUrl(
  @Schema(description = "URL to upload the image file to, as multipart field 'image'") val uploadUrl: String,
  @Schema(description = "How long the URL stays valid") val expiresInSeconds: Long,
)

data class UploadedImageResult(
  @Schema(description = "ID to reference in the screenshots field of create_keys or add_key_screenshots")
  val uploadedImageId: Long,
)

data class AddedKeyScreenshots(
  @Schema(description = "Always true") val success: Boolean,
  @Schema(description = "Number of entries in keyScreenshots") val keyCount: Int,
)

data class ScreenshotResult(
  @Schema(description = "ID of the screenshot") val screenshotId: Long,
  @Schema(description = "What the screenshot shows, null when it was attached without one") val description: String?,
  @Schema(description = "Width of the image in pixels") val width: Int,
  @Schema(description = "Height of the image in pixels") val height: Int,
  @Schema(description = "URL of the full image") val url: String,
  @Schema(description = "URL of a small preview of the image") val thumbnailUrl: String,
)

data class ScreenshotPosition(
  @Schema(description = "X coordinate in pixels") val x: Int,
  @Schema(description = "Y coordinate in pixels") val y: Int,
  @Schema(description = "Width in pixels") val width: Int,
  @Schema(description = "Height in pixels") val height: Int,
)

data class KeyScreenshot(
  @JsonUnwrapped val screenshot: ScreenshotResult,
  @Schema(description = "Positions of the key's text in the screenshot") val positions: List<ScreenshotPosition>?,
)

data class KeyScreenshots(
  @Schema(description = "The screenshots attached to the key") val screenshots: List<KeyScreenshot>,
)

data class ListedScreenshot(
  @JsonUnwrapped val screenshot: ScreenshotResult,
  @Schema(description = "Number of keys the screenshot is attached to") val keyCount: Int,
  @Schema(description = "The first ${ScreenshotMcpTools.MAX_LISTED_KEYS} keys the screenshot is attached to")
  val keys: List<KeyRef>,
)

data class RemovedKeyScreenshots(
  @Schema(description = "Always true") val removed: Boolean,
  @Schema(description = "Number of screenshot IDs given") val screenshotCount: Int,
)

data class DeletedScreenshots(
  @Schema(description = "Always true") val deleted: Boolean,
  @Schema(description = "Number of screenshots deleted") val screenshotCount: Int,
  @Schema(description = "Number of keys the screenshots were removed from") val keyCount: Int,
)

data class SuggestionAuthor(
  @Schema(description = "ID of the user") val id: Long,
  @Schema(description = "Name of the user") val name: String,
)

data class SuggestionResult(
  @Schema(description = "ID of the suggestion") val id: Long,
  @Schema(description = "The suggested translation text") val translation: String?,
  @Schema(description = "State of the suggestion") val state: TranslationSuggestionState,
  @Schema(description = "Whether the suggestion is a plural") val isPlural: Boolean,
  @Schema(description = "Who made the suggestion") val author: SuggestionAuthor?,
  @Schema(description = "When the suggestion was made, in milliseconds since the Unix epoch") val createdAt: Long?,
)

data class AcceptedSuggestion(
  @Schema(description = "The accepted suggestion") val accepted: SuggestionResult,
  @Schema(description = "IDs of the other suggestions declined by declineOther") val declined: List<Long>,
)

data class TranslationResult(
  @Schema(description = "Tag of the language") val languageTag: String,
  @Schema(description = "The translation text, null when not translated") val text: String?,
  @Schema(description = "State of the translation") val state: TranslationState,
)

data class TranslationWithOutdated(
  @JsonUnwrapped val translation: TranslationResult,
  @Schema(description = "Whether the translation is flagged as outdated") val outdated: Boolean,
)

data class KeyTranslations(
  @JsonUnwrapped val key: KeyIdentity,
  @Schema(description = "One entry per language") val translations: List<TranslationWithOutdated>,
)

data class SetTranslations(
  @JsonUnwrapped val key: KeyIdentity,
  @Schema(description = "The translations that were set") val translations: List<TranslationResult>,
)

data class CommentResult(
  @Schema(description = "ID of the comment") val id: Long,
  @Schema(description = "The comment text") val text: String,
  @Schema(description = "Whether the comment is resolved") val resolved: Boolean,
  @Schema(description = "State of the comment") val state: TranslationCommentState,
)

data class ProjectDescription(
  @Schema(description = "The project description, null when not set") val description: String?,
)

data class LanguageDescription(
  @Schema(description = "Tag of the language") val languageTag: String,
  @Schema(description = "Name of the language") val languageName: String,
  @Schema(description = "The language description, null when not set") val description: String?,
)

data class LanguageDescriptions(
  @Schema(description = "One entry per language except the base language") val items: List<LanguageDescription>,
)

data class SetLanguageDescription(
  @Schema(description = "Tag of the language") val languageTag: String,
  @Schema(description = "The language description, null when cleared") val description: String?,
)

data class GlossaryResult(
  @Schema(description = "ID of the glossary") val id: Long,
  @Schema(description = "Name of the glossary") val name: String,
  @Schema(description = "Tag of the language the terms are written in") val baseLanguageTag: String,
)

data class GlossaryProject(
  @Schema(description = "ID of the project") val id: Long,
  @Schema(description = "Name of the project") val name: String,
)

data class GlossaryDetail(
  @JsonUnwrapped val glossary: GlossaryResult,
  @Schema(description = "The projects that use the glossary") val assignedProjects: List<GlossaryProject>,
)

data class DeletedGlossary(
  @Schema(description = "Always true") val deleted: Boolean,
)

data class DeletedGlossaryTerms(
  @Schema(description = "Always true") val deleted: Boolean,
)

data class GlossaryTermResult(
  @Schema(description = "ID of the term") val id: Long,
  @Schema(description = "Explanation or definition of the term") val description: String,
  @Schema(description = "The term stays the same in every language") val flagNonTranslatable: Boolean,
  @Schema(description = "Matching the term distinguishes uppercase and lowercase") val flagCaseSensitive: Boolean,
  @Schema(description = "The term is a shortened form of a word or phrase") val flagAbbreviation: Boolean,
  @Schema(description = "The term must not be used in translations") val flagForbiddenTerm: Boolean,
)

data class GlossaryTermWithText(
  @JsonUnwrapped val term: GlossaryTermResult,
  @Schema(description = "The term in the glossary's base language, null when it has none") val text: String?,
)

data class GlossaryTermTranslationResult(
  @Schema(description = "Tag of the language") val languageTag: String,
  @Schema(description = "The translation, null when it was deleted") val text: String?,
)

data class ListedGlossaryTerm(
  @JsonUnwrapped val term: GlossaryTermResult,
  @Schema(description = "The translations of the term, including the base language")
  val translations: List<GlossaryTermTranslationResult>,
)

data class ProjectGlossaries(
  @Schema(description = "The glossaries assigned to the project") val items: List<GlossaryResult>,
)

data class GlossaryHighlight(
  @Schema(description = "Index of the first character of the occurrence in the text") val start: Int,
  @Schema(description = "Index just after the last character of the occurrence in the text") val end: Int,
  @Schema(description = "ID of the glossary the term belongs to") val glossaryId: Long,
  @Schema(description = "The term found in the text, with its translations") val term: ListedGlossaryTerm,
)

data class GlossaryHighlights(
  @Schema(description = "One entry per occurrence of a glossary term in the text") val items: List<GlossaryHighlight>,
)

data class GlossaryActivity(
  @Schema(description = "ID of the revision, for list_glossary_activity_modified_entities") val revisionId: Long,
  @Schema(description = "When the change was made, in milliseconds since the Unix epoch") val timestamp: Long,
  @Schema(description = "Type of the change, one of the values the type argument accepts") val type: String,
  @Schema(description = "ID of the user who made the change") val authorId: Long?,
  @Schema(description = "Username of the user who made the change") val authorUsername: String?,
  @Schema(description = "Number of modified entities per entity class") val counts: Map<String, Long>?,
)

data class GlossaryModifiedEntity(
  @Schema(description = "Class of the entity: Glossary, GlossaryTerm or GlossaryTermTranslation")
  val entityClass: String,
  @Schema(description = "ID of the entity") val entityId: Long,
  @Schema(description = "Whether the entity still exists, null when not known") val exists: Boolean?,
  @Schema(description = "Old and new value of every changed property, by property name")
  val modifications: Map<String, Any?>,
  @Schema(description = "Properties that describe the entity") val description: Map<String, Any?>?,
  @Schema(description = "The entities this entity belongs to, by relation name") val relations: Map<String, Any?>?,
)
