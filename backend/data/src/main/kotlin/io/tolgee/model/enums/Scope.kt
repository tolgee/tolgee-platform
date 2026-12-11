package io.tolgee.model.enums

import com.fasterxml.jackson.annotation.JsonValue
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException

enum class Scope(
  @get:JsonValue
  var value: String,
  /**
   * True for scopes that govern organization-level resources.
   */
  val organizationLevel: Boolean = false,
) {
  TRANSLATIONS_VIEW("translations.view"),
  TRANSLATIONS_EDIT("translations.edit"),
  TRANSLATIONS_SUGGEST("translations.suggest"),
  TRANSLATION_SUGGESTIONS_MANAGE("translation-suggestions.manage"),
  TRANSLATION_SUGGESTIONS_OWN_ACCESS("translation-suggestions.own-access"),
  KEYS_EDIT("keys.edit"),
  SCREENSHOTS_UPLOAD("screenshots.upload"),
  SCREENSHOTS_DELETE("screenshots.delete"),
  SCREENSHOTS_VIEW("screenshots.view"),
  ACTIVITY_VIEW("activity.view"),
  ACTIVITY_CONTRIBUTIONS_VIEW("activity-contributions.view"),
  LANGUAGES_EDIT("languages.edit"),
  ADMIN("admin"),
  PROJECT_EDIT("project.edit"),
  MEMBERS_VIEW("members.view"),
  MEMBERS_EDIT("members.edit"),
  TRANSLATIONS_COMMENTS_ADD("translation-comments.add"),
  TRANSLATIONS_COMMENTS_EDIT("translation-comments.edit"),
  TRANSLATIONS_COMMENTS_SET_STATE("translation-comments.set-state"),
  TRANSLATIONS_STATE_EDIT("translations.state-edit"),
  KEYS_VIEW("keys.view"),
  KEYS_DELETE("keys.delete"),
  KEYS_CREATE("keys.create"),
  BATCH_JOBS_VIEW("batch-jobs.view"),
  BATCH_JOBS_CANCEL("batch-jobs.cancel"),
  BATCH_PRE_TRANSLATE_BY_TM("translations.batch-by-tm"),
  BATCH_MACHINE_TRANSLATE("translations.batch-machine"),
  CONTENT_DELIVERY_MANAGE("content-delivery.manage"),
  CONTENT_DELIVERY_PUBLISH("content-delivery.publish"),
  WEBHOOKS_MANAGE("webhooks.manage"),
  TASKS_VIEW("tasks.view"),
  TASKS_EDIT("tasks.edit"),
  TASKS_ASSIGNED_ACCESS("tasks.assigned-access"),
  PROMPTS_VIEW("prompts.view"),
  PROMPTS_EDIT("prompts.edit"),
  TRANSLATION_LABEL_MANAGE("translation-labels.manage"),
  TRANSLATION_LABEL_ASSIGN("translation-labels.assign"),
  ALL_VIEW("all.view"),
  BRANCH_MANAGEMENT("branch.management"),
  BRANCH_PROTECTED_MODIFY("branch.protected-modify"),
  ORGANIZATION_QUOTAS_VIEW("organization-quotas.view"),
  APPS_MANAGE("apps.manage"),

  // Organization-level scopes. Held via the organization role, never selectable in a project context.
  ORGANIZATION_MEMBERS_VIEW("organization-members.view", organizationLevel = true),
  ORGANIZATION_MEMBERS_MANAGE("organization-members.manage", organizationLevel = true),
  ORGANIZATION_USAGE_VIEW("organization-usage.view", organizationLevel = true),
  ORGANIZATION_PROJECTS_CREATE("organization-projects.create", organizationLevel = true),
  ORGANIZATION_SETTINGS_MANAGE("organization-settings.manage", organizationLevel = true),
  ORGANIZATION_DELETE("organization.delete", organizationLevel = true),
  ORGANIZATION_APPS_MANAGE("organization-apps.manage", organizationLevel = true),
  ORGANIZATION_SLACK_MANAGE("organization-slack.manage", organizationLevel = true),
  ORGANIZATION_AI_MANAGE("organization-ai.manage", organizationLevel = true),
  ORGANIZATION_GLOSSARIES_MANAGE("organization-glossaries.manage", organizationLevel = true),
  ORGANIZATION_GLOSSARY_TERMS_MANAGE("organization-glossary-terms.manage", organizationLevel = true),
  ORGANIZATION_TRANSLATION_MEMORY_VIEW("organization-translation-memory.view", organizationLevel = true),
  ORGANIZATION_TRANSLATION_MEMORY_MANAGE("organization-translation-memory.manage", organizationLevel = true),
  ORGANIZATION_TRANSLATION_MEMORY_ENTRIES_MANAGE(
    "organization-translation-memory-entries.manage",
    organizationLevel = true,
  ),
  ORGANIZATION_BILLING_VIEW("organization-billing.view", organizationLevel = true),
  ORGANIZATION_BILLING_MANAGE("organization-billing.manage", organizationLevel = true),
  ;

  fun expand() = Scope.expand(this)

  fun isReadOnly() = Scope.isReadOnly(this)

  companion object {
    val readOnlyScopes by lazy { ALL_VIEW.expand() }

    /** Every scope grantable in a project context, i.e. all but the [organizationLevel] ones. */
    val projectAssignable by lazy { entries.filter { !it.organizationLevel }.toSet() }

    /**
     * Organization-level scopes ([organizationLevel]) are held via the organization role and must
     * never be stored on a project permission or a project API key. Call this before persisting any
     * caller-supplied project scope set.
     */
    fun assertProjectAssignable(scopes: Collection<Scope>) {
      if (scopes.any { it.organizationLevel }) {
        throw BadRequestException(Message.ORGANIZATION_SCOPE_NOT_ASSIGNABLE_TO_PROJECT)
      }
    }

    private val keysView = HierarchyItem(KEYS_VIEW)
    private val translationsView = HierarchyItem(TRANSLATIONS_VIEW, listOf(keysView))
    private val screenshotsView = HierarchyItem(SCREENSHOTS_VIEW, listOf(keysView))
    private val translationsEdit = HierarchyItem(TRANSLATIONS_EDIT, listOf(translationsView))
    private val tasksView = HierarchyItem(TASKS_VIEW, listOf(translationsView))
    private val suggestionsOwnAccess = HierarchyItem(TRANSLATION_SUGGESTIONS_OWN_ACCESS, listOf(translationsView))
    private val activityView = HierarchyItem(ACTIVITY_VIEW, listOf(HierarchyItem(ACTIVITY_CONTRIBUTIONS_VIEW)))
    private val membersView = HierarchyItem(MEMBERS_VIEW)
    private val batchJobsView = HierarchyItem(BATCH_JOBS_VIEW)
    private val promptsView = HierarchyItem(PROMPTS_VIEW)

    val hierarchy =
      HierarchyItem(
        ADMIN,
        listOf(
          translationsEdit,
          HierarchyItem(
            KEYS_EDIT,
            listOf(
              keysView,
            ),
          ),
          HierarchyItem(
            KEYS_DELETE,
            listOf(
              keysView,
            ),
          ),
          HierarchyItem(
            KEYS_CREATE,
            listOf(keysView),
          ),
          HierarchyItem(
            SCREENSHOTS_UPLOAD,
            listOf(
              screenshotsView,
            ),
          ),
          HierarchyItem(
            SCREENSHOTS_DELETE,
            listOf(
              screenshotsView,
            ),
          ),
          HierarchyItem(TASKS_EDIT, listOf(tasksView)),
          HierarchyItem(TASKS_ASSIGNED_ACCESS),
          HierarchyItem(
            PROMPTS_EDIT,
            listOf(
              promptsView,
              HierarchyItem(PROJECT_EDIT),
              HierarchyItem(LANGUAGES_EDIT),
              translationsView,
              screenshotsView,
            ),
          ),
          activityView,
          HierarchyItem(LANGUAGES_EDIT, listOf(HierarchyItem(PROMPTS_VIEW))),
          HierarchyItem(PROJECT_EDIT),
          HierarchyItem(
            MEMBERS_EDIT,
            listOf(membersView),
          ),
          HierarchyItem(
            TRANSLATIONS_COMMENTS_SET_STATE,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATIONS_COMMENTS_ADD,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATION_LABEL_MANAGE,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATION_LABEL_ASSIGN,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATIONS_COMMENTS_EDIT,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATIONS_STATE_EDIT,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATIONS_SUGGEST,
            listOf(translationsView),
          ),
          HierarchyItem(
            TRANSLATION_SUGGESTIONS_MANAGE,
            listOf(translationsView, suggestionsOwnAccess),
          ),
          batchJobsView,
          HierarchyItem(BATCH_JOBS_CANCEL),
          HierarchyItem(BATCH_PRE_TRANSLATE_BY_TM, listOf(translationsEdit)),
          HierarchyItem(BATCH_MACHINE_TRANSLATE, listOf(translationsEdit)),
          HierarchyItem(CONTENT_DELIVERY_MANAGE, listOf(HierarchyItem(CONTENT_DELIVERY_PUBLISH))),
          HierarchyItem(WEBHOOKS_MANAGE),
          HierarchyItem(
            ALL_VIEW,
            listOf(
              translationsView,
              screenshotsView,
              activityView,
              membersView,
              keysView,
              batchJobsView,
              tasksView,
              promptsView,
              HierarchyItem(ORGANIZATION_QUOTAS_VIEW),
            ),
          ),
          HierarchyItem(BRANCH_MANAGEMENT),
          HierarchyItem(BRANCH_PROTECTED_MODIFY, listOf(translationsEdit)),
          HierarchyItem(APPS_MANAGE),
        ),
      )

    private fun expand(item: HierarchyItem): MutableSet<Scope> {
      val descendants =
        item.requires
          .flatMap {
            expand(it)
          }.toMutableSet()

      descendants.add(item.scope)
      return descendants
    }

    private fun getScopeHierarchyItems(
      root: HierarchyItem,
      scope: Scope,
    ): List<HierarchyItem> {
      val items = mutableListOf<HierarchyItem>()
      if (root.scope == scope) {
        items.add(root)
      }
      root.requires.forEach { items.addAll(getScopeHierarchyItems(it, scope)) }
      return items
    }

    private fun getScopeHierarchyItems(scope: Scope): Array<HierarchyItem> {
      return getScopeHierarchyItems(root = hierarchy, scope).toTypedArray()
    }

    fun expand(scope: Scope): Array<Scope> {
      val hierarchyItems = getScopeHierarchyItems(scope)
      return hierarchyItems.flatMap { expand(it) }.toSet().toTypedArray()
    }

    /**
     * Returns all scopes recursively
     *
     * Example: When permittedScopes == [ADMIN], it returns all the scopes which is included in
     * ADMIN scope, (TRANSLATION_VIEW, KEYS_EDIT, etc.)
     *
     */
    fun expand(permittedScopes: Array<Scope>?): Array<Scope> {
      permittedScopes ?: return arrayOf()
      return permittedScopes.flatMap { expand(it).toList() }.toSet().toTypedArray()
    }

    fun expand(permittedScopes: Collection<Scope>): Array<Scope> {
      return expand(permittedScopes.toTypedArray())
    }

    /**
     * Returns all possible scopes that contain required scope
     *
     * Example: When permittedScope === KEYS_VIEW, it returns [KEYS_VIEW, KEYS_EDIT, ADMIN]
     * when user has any of these scopes, he effectively has KEYS_VIEW
     */
    fun selfAndAncestors(
      permittedScope: Scope,
      root: HierarchyItem = hierarchy,
    ): List<Scope> {
      val result = mutableSetOf<Scope>()
      root.requires.forEach {
        result.addAll(selfAndAncestors(permittedScope, it))
      }
      if (result.isNotEmpty() || root.scope === permittedScope) {
        result.add(root.scope)
      }
      return result.toList()
    }

    fun fromValue(value: String): Scope {
      for (scope in entries) {
        if (scope.value == value) {
          return scope
        }
      }
      throw NotFoundException(Message.SCOPE_NOT_FOUND)
    }

    fun parse(scopes: Collection<String>?): Set<Scope> {
      scopes ?: return setOf()
      return scopes
        .map { stringScope ->
          Scope.entries.find { it.value == stringScope } ?: throw BadRequestException(
            Message.SCOPE_NOT_FOUND,
            listOf(stringScope),
          )
        }.toSet()
    }

    fun isReadOnly(scope: Scope): Boolean {
      return readOnlyScopes.contains(scope)
    }

    fun areAllReadOnly(scopes: Array<Scope>?): Boolean {
      return scopes?.all { isReadOnly(it) } ?: true
    }
  }

  data class HierarchyItem(
    val scope: Scope,
    val requires: List<HierarchyItem> = listOf(),
  )
}
