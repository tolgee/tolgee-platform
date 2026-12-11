package io.tolgee.mcp.tools

import io.tolgee.batch.data.BatchJobType
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.TranslationSuggestionState

fun SchemaBuilder.keyNameAndNamespace() {
  string("keyName", "Name of the key")
  string("namespace", "Namespace of the key, null when it has none", nullable = true)
}

fun SchemaBuilder.keyIdentity() {
  number("keyId", "ID of the key")
  keyNameAndNamespace()
}

fun SchemaBuilder.translationFields() {
  string("languageTag", "Tag of the language")
  string("text", "The translation text, null when not translated", nullable = true)
  string("state", "State of the translation", enum = TranslationState.entries.map { it.name })
}

fun SchemaBuilder.outdatedField() {
  boolean("outdated", "Whether the translation is flagged as outdated")
}

fun SchemaBuilder.batchJobFields() {
  number("jobId", "ID of the batch job, for get_batch_job_status")
  string("status", "Status of the job", enum = BatchJobStatus.entries.map { it.name })
  string("type", "Type of the job", enum = BatchJobType.entries.map { it.name })
  number("totalItems", "Number of items the job processes")
}

fun SchemaBuilder.branchFields() {
  number("id", "ID of the branch")
  string("name", "Name of the branch")
  boolean("isDefault", "Whether it is the default branch of the project")
  boolean("isProtected", "Whether the branch is protected from direct changes")
}

fun SchemaBuilder.languageFields() {
  number("id", "ID of the language")
  string("name", "Display name of the language")
  string("tag", "Language tag (e.g. 'de')")
  string("originalName", "Native name of the language", nullable = true)
  string("flagEmoji", "Flag emoji of the language", nullable = true)
}

fun SchemaBuilder.projectFields() {
  number("id", "ID of the project")
  string("name", "Name of the project")
  string("slug", "Slug of the project", nullable = true)
  string("description", "Description of the project", nullable = true)
}

fun SchemaBuilder.screenshotFields() {
  number("screenshotId", "ID of the screenshot")
  string("description", "What the screenshot shows, null when it was attached without one", nullable = true)
  number("width", "Width of the image in pixels")
  number("height", "Height of the image in pixels")
  string("url", "URL of the full image")
  string("thumbnailUrl", "URL of a small preview of the image")
}

fun SchemaBuilder.suggestionFields() {
  number("id", "ID of the suggestion")
  string("translation", "The suggested translation text", nullable = true)
  string("state", "State of the suggestion", enum = TranslationSuggestionState.entries.map { it.name })
  boolean("isPlural", "Whether the suggestion is a plural")
  objectField("author", "Who made the suggestion", nullable = true) {
    number("id", "ID of the user")
    string("name", "Name of the user")
  }
  number("createdAt", "When the suggestion was made, in milliseconds since the Unix epoch", nullable = true)
}

fun SchemaBuilder.commentFields() {
  number("id", "ID of the comment")
  string("text", "The comment text")
  boolean("resolved", "Whether the comment is resolved")
  string("state", "State of the comment", enum = TranslationCommentState.entries.map { it.name })
}
