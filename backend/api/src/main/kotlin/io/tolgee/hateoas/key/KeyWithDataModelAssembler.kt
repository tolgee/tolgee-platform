package io.tolgee.hateoas.key

import io.tolgee.api.v2.controllers.translation.TranslationsController
import io.tolgee.api.v2.hateoas.invitation.TagModelAssembler
import io.tolgee.hateoas.screenshot.ScreenshotModel
import io.tolgee.hateoas.screenshot.ScreenshotModelAssembler
import io.tolgee.hateoas.translations.TranslationModel
import io.tolgee.hateoas.translations.TranslationModelAssembler
import io.tolgee.model.enums.Scope
import io.tolgee.model.key.Key
import io.tolgee.service.security.SecurityService
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

@Component
class KeyWithDataModelAssembler(
  private val tagModelAssembler: TagModelAssembler,
  private val translationModelAssembler: TranslationModelAssembler,
  private val screenshotModelAssembler: ScreenshotModelAssembler,
  private val securityService: SecurityService,
) : RepresentationModelAssemblerSupport<Key, KeyWithDataModel>(
    TranslationsController::class.java,
    KeyWithDataModel::class.java,
  ) {
  override fun toModel(entity: Key) =
    KeyWithDataModel(
      id = entity.id,
      name = entity.name,
      namespace = entity.namespace?.name,
      translations = viewableTranslations(entity),
      tags =
        entity.keyMeta
          ?.tags
          ?.map { tagModelAssembler.toModel(it) }
          ?.toSet() ?: setOf(),
      screenshots = viewableScreenshots(entity),
      description = entity.keyMeta?.description,
      isPlural = entity.isPlural,
      pluralArgName = entity.pluralArgName,
      custom = entity.keyMeta?.custom ?: mapOf(),
      maxCharLimit = entity.maxCharLimit,
      branch = entity.branch?.name,
      usageContext = entity.keyMeta?.usageContext,
    )

  private fun viewableTranslations(key: Key): Map<String, TranslationModel> {
    if (!securityService.currentPermittedScopesContain(Scope.TRANSLATIONS_VIEW)) return emptyMap()
    val translations = key.translations.filter { it.language.deletedAt == null }.associateBy { it.language.tag }
    val viewableTags = securityService.filterViewPermissionByTag(key.project.id, translations.keys)
    return translations.filterKeys { it in viewableTags }.mapValues { translationModelAssembler.toModel(it.value) }
  }

  private fun viewableScreenshots(key: Key): List<ScreenshotModel> {
    if (!securityService.currentPermittedScopesContain(Scope.SCREENSHOTS_VIEW)) return emptyList()
    return key.keyScreenshotReferences.map { screenshotModelAssembler.toModel(it.screenshot) }
  }
}
