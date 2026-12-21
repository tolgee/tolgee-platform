package io.tolgee.api.v2.controllers

import io.tolgee.api.mcp.McpFacade
import io.tolgee.api.mcp.checkValid
import io.tolgee.dtos.request.key.TagKeyDto
import io.tolgee.model.key.Tag
import io.tolgee.security.ProjectHolder
import io.tolgee.service.key.TagService
import io.tolgee.service.security.SecurityService
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class TagsFacade(
  private val tagService: TagService,
  private val projectHolder: ProjectHolder,
  private val validator: Validator,
  private val securityService: SecurityService,
) : McpFacade {
  fun getProjectTags(
    search: String?,
    pageable: Pageable,
    literalSearch: Boolean = false,
  ): Page<Tag> = tagService.getProjectTags(projectHolder.project.id, search, pageable, literalSearch)

  fun tagKey(
    keyId: Long,
    dto: TagKeyDto,
  ): Tag {
    validator.checkValid(dto)
    return tagService.tagKey(projectHolder.project.id, keyId, dto.name.trim())
  }

  fun tagKeysById(keyIdToTags: Map<Long, List<String>>): Map<Long, List<Tag>> {
    val trimmed =
      keyIdToTags.mapValues { (_, tags) ->
        tags.map { tag ->
          validator.checkValid(TagKeyDto(tag))
          tag.trim()
        }
      }
    securityService.checkBranchModifyByKeyIds(projectHolder.projectEntity, keyIdToTags.keys.toList())
    return tagService.tagKeysById(projectHolder.project.id, trimmed)
  }

  fun untagKeysById(keyIdToTags: Map<Long, List<String>>) {
    securityService.checkBranchModifyByKeyIds(projectHolder.projectEntity, keyIdToTags.keys.toList())
    tagService.untagKeys(projectHolder.project.id, keyIdToTags)
  }

  fun getTagNamesByKeyId(keyIds: Collection<Long>): Map<Long, List<String>> {
    if (keyIds.isEmpty()) return emptyMap()
    return tagService.getTagsForKeyIds(keyIds).mapValues { (_, tags) -> tags.map { it.name }.sorted() }
  }
}
