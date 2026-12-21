package io.tolgee.ee.api.v2.controllers.glossary

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.api.v2.controllers.glossary.GlossaryFacade
import io.tolgee.constants.Feature
import io.tolgee.ee.api.v2.hateoas.assemblers.glossary.GlossaryTermHighlightModelAssembler
import io.tolgee.ee.api.v2.hateoas.model.glossary.GlossaryTermHighlightModel
import io.tolgee.ee.data.glossary.GlossaryHighlightsRequest
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiUnstableOperationExtension
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.ReadOnlyOperation
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresProjectPermissions
import jakarta.validation.Valid
import org.springframework.hateoas.CollectionModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/projects/{projectId:[0-9]+}/glossary-highlights")
@OpenApiUnstableOperationExtension
@Tag(name = "Glossary term highlights")
class GlossaryTermHighlightsController(
  private val glossaryFacade: GlossaryFacade,
  private val modelAssembler: GlossaryTermHighlightModelAssembler,
) {
  @PostMapping
  @Operation(summary = "Returns glossary term highlights for specified text")
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.GLOSSARY)
  fun getHighlights(
    @RequestBody @Valid
    dto: GlossaryHighlightsRequest,
  ): CollectionModel<GlossaryTermHighlightModel> {
    val highlights = glossaryFacade.getHighlights(dto.text, dto.languageTag)
    return modelAssembler.toCollectionModel(highlights)
  }
}
