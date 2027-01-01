package io.tolgee.api.v2.controllers

import io.tolgee.api.mcp.McpFacade
import io.tolgee.dtos.request.ImageUploadInfoDto
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.UploadedImage
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.ImageUploadService
import io.tolgee.service.mcp.IssuedUploadUrl
import io.tolgee.service.mcp.McpImageUploadUrlService
import io.tolgee.service.security.SecurityService
import org.springframework.core.io.InputStreamSource
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile

@Service
class ImageUploadFacade(
  private val imageUploadService: ImageUploadService,
  private val authenticationFacade: AuthenticationFacade,
  private val mcpImageUploadUrlService: McpImageUploadUrlService,
  private val securityService: SecurityService,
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
  ): UploadedImage {
    securityService.checkCredentialCanManageUploadedImages()
    return imageUploadService.store(image, authenticationFacade.authenticatedUserEntity, info)
  }

  fun issueUploadUrl(): IssuedUploadUrl {
    securityService.checkCredentialCanManageUploadedImages()
    return mcpImageUploadUrlService.issueUploadUrl(authenticationFacade.authenticatedUser.id)
  }

  fun delete(ids: Set<Long>) {
    securityService.checkCredentialCanManageUploadedImages()
    val images = imageUploadService.find(ids)
    val userId = authenticationFacade.authenticatedUser.id
    if (images.any { it.userAccount.id != userId }) throw PermissionException()
    images.forEach { imageUploadService.delete(it) }
  }
}
