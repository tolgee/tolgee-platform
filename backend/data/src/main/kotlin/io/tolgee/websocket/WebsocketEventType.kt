package io.tolgee.websocket

enum class WebsocketEventType(
  private val carriesLanguageData: Boolean,
) {
  TRANSLATION_DATA_MODIFIED(carriesLanguageData = true),
  BATCH_JOB_PROGRESS(carriesLanguageData = false),
  NOTIFICATIONS_CHANGED(carriesLanguageData = false),
  QA_ISSUES_UPDATED(carriesLanguageData = true),
  AI_REVIEW_UPDATED(carriesLanguageData = true),
  ;

  val typeName get() = name.lowercase().replace("_", "-")

  fun projectDestinationFor(projectId: Long) = "/projects/$projectId/$typeName"

  fun userDestinationFor(userId: Long) = "/users/$userId/$typeName"

  companion object {
    private val languageDataTypeNames = entries.filter { it.carriesLanguageData }.map { it.typeName }.toSet()

    fun carriesLanguageData(destination: String) = destination.substringAfterLast('/') in languageDataTypeNames
  }
}
