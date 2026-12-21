package io.tolgee.api.v2.controllers

import io.tolgee.api.mcp.McpFacade
import io.tolgee.dtos.request.ImageUploadInfoDto
import io.tolgee.model.UploadedImage
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.ImageUploadService
import io.tolgee.service.mcp.IssuedUploadUrl
import io.tolgee.service.mcp.McpImageUploadUrlService
import org.springframework.core.io.InputStreamSource
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile

@Service
class ImageUploadFacade(
  private val imageUploadService: ImageUploadService,
  private val authenticationFacade: AuthenticationFacade,
  private val mcpImageUploadUrlService: McpImageUploadUrlService,
) : McpFacade {
  fun upload(
    image: MultipartFile,
    info: ImageUploadInfoDto?,
  ): UploadedImage {
    imageUploadService.validateIsImage(image)
    return store(image, info)
  }

  fun store(
    image: InputStreamSource,
    info: ImageUploadInfoDto? = null,
  ): UploadedImage = imageUploadService.store(image, authenticationFacade.authenticatedUserEntity, info)

  fun issueUploadUrl(): IssuedUploadUrl =
    mcpImageUploadUrlService.issueUploadUrl(authenticationFacade.authenticatedUser.id)
}
