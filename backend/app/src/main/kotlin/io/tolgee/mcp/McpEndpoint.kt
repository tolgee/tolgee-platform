package io.tolgee.mcp

enum class McpEndpoint(
  val path: String,
) {
  DEVELOPER(McpConstants.DEVELOPER_ENDPOINT_PATH),
  LINGUIST(McpConstants.LINGUIST_ENDPOINT_PATH),
  ;

  fun offers(tool: String): Boolean {
    if (tool in LINGUIST_ONLY_TOOLS) return this == LINGUIST
    if (this == DEVELOPER) return true
    return tool in LINGUIST_SHARED_TOOLS
  }

  companion object {
    val LINGUIST_ONLY_TOOLS =
      setOf(
        "set_translation_state",
        "set_translation_outdated",
        "add_translation_comment",
        "list_translation_comments",
        "set_translation_comment_resolved",
        "create_suggestion",
      )

    val LINGUIST_SHARED_TOOLS =
      setOf(
        "list_projects",
        "list_languages",
        "list_namespaces",
        "list_tags",
        "list_keys",
        "search_keys",
        "get_key",
        "get_translations",
        "set_translation",
        "get_project_language_statistics",
        "list_keys_with_suggestions",
        "list_suggestions",
        "accept_suggestion",
        "decline_suggestion",
        "machine_translate",
        "get_batch_job_status",
        "list_branches",
      )
  }
}
