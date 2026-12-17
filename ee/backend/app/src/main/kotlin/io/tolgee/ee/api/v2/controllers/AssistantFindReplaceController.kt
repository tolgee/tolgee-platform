package io.tolgee.ee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.activity.RequestActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.constants.Message
import io.tolgee.ee.data.assistant.FindReplaceApplyModel
import io.tolgee.ee.data.assistant.FindReplaceApplyRequest
import io.tolgee.ee.data.assistant.FindReplaceMatchesModel
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.enums.Scope
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationFindReplaceService
import org.springframework.data.domain.PageRequest
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(value = ["/v2/projects/{projectId:[0-9]+}/assistant/find-replace"])
@Tag(name = "AI assistant")
class AssistantFindReplaceController(
  private val findReplaceService: TranslationFindReplaceService,
  private val languageService: LanguageService,
  private val securityService: SecurityService,
  private val projectHolder: ProjectHolder,
) {
  @GetMapping("/matches")
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @Operation(summary = "List the translations of one language that contain a text")
  fun getMatches(
    @RequestParam languageTag: String,
    @RequestParam find: String,
    @RequestParam(defaultValue = "false") caseSensitive: Boolean,
    @RequestParam(defaultValue = "0") page: Int,
    @RequestParam(defaultValue = "20") size: Int,
  ): FindReplaceMatchesModel {
    val projectId = projectHolder.project.id
    val language = findLanguage(languageTag)
    securityService.checkLanguageViewPermission(projectId, listOf(language.id))
    val matches =
      findReplaceService.findMatches(
        projectId,
        language.id,
        find,
        caseSensitive,
        PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE)),
      )
    return FindReplaceMatchesModel(matches.content, matches.totalElements)
  }

  @PostMapping("/apply")
  @RequiresProjectPermissions([Scope.TRANSLATIONS_EDIT])
  @RequestActivity(ActivityType.SET_TRANSLATIONS)
  @Operation(summary = "Replace a text in the translations of one language, except in the excluded keys")
  fun apply(
    @RequestBody request: FindReplaceApplyRequest,
  ): FindReplaceApplyModel {
    val projectId = projectHolder.project.id
    val language = findLanguage(request.languageTag)
    securityService.checkLanguageTranslatePermissionsByTag(setOf(language.tag), projectId, null)
    val replacedCount =
      findReplaceService.apply(
        projectId,
        language,
        request.find,
        request.replace,
        request.caseSensitive,
        request.excludedKeyIds.toSet(),
      )
    return FindReplaceApplyModel(replacedCount)
  }

  private fun findLanguage(tag: String) =
    languageService.findByTag(tag, projectHolder.project.id) ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)

  companion object {
    private const val MAX_PAGE_SIZE = 100
  }
}
