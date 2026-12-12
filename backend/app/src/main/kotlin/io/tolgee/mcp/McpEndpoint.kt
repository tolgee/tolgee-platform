package io.tolgee.mcp

enum class McpEndpoint(
  val path: String,
) {
  DEVELOPER(McpConstants.DEVELOPER_ENDPOINT_PATH),
  LINGUIST(McpConstants.LINGUIST_ENDPOINT_PATH),
  ;

  fun offers(tool: String): Boolean = this == DEVELOPER || tool in LINGUIST_TOOLS

  companion object {
    val LINGUIST_TOOLS =
      setOf(
        "set_translation_state",
        "set_translation_outdated",
        "add_translation_comment",
        "list_translation_comments",
        "set_translation_comment_resolved",
        "create_suggestion",
        "list_projects",
        "get_project",
        "get_key_screenshots",
        "list_screenshots",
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
        "get_project_description",
        "set_project_description",
        "list_language_descriptions",
        "set_language_description",
        "list_glossaries",
        "get_glossary",
        "create_glossary",
        "update_glossary",
        "delete_glossary",
        "list_glossary_terms",
        "create_glossary_term",
        "update_glossary_term",
        "delete_glossary_terms",
        "set_glossary_term_translation",
        "list_glossary_activity",
        "list_glossary_activity_modified_entities",
        "list_project_glossaries",
        "get_glossary_highlights",
      )
  }
}
