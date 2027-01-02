/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.api.v2.controllers.v2ImageUploadController

import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.fixtures.andPrettyPrint
import io.tolgee.fixtures.satisfies
import io.tolgee.security.authentication.JwtService
import io.tolgee.testing.ContextRecreatingTest
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assertions.Assertions.assertThat
import org.assertj.core.data.Offset
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.test.context.SpringBootTest
import java.time.Duration

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ContextRecreatingTest
@SpringBootTest(
  properties = [
    "tolgee.authentication.secured-image-timestamp-max-age=10000",
  ],
)
class SecuredV2ImageUploadControllerTest : AbstractV2ImageUploadControllerTest() {
  @AfterEach
  fun clear() {
    clearForcedDate()
  }

  @Test
  fun `does not serve an uploaded image without a token by default`() {
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)
    performGet("/uploaded-images/${image.filenameWithExtension}").andIsNotFound
  }

  @Test
  fun `serves an uploaded image without a token when authentication is disabled`() {
    userAccount!!.isInitialUser = true
    userAccountService.save(userAccount!!)
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)
    tolgeeProperties.authentication.enabled = false
    try {
      performGet("/uploaded-images/${image.filenameWithExtension}").andIsOk
    } finally {
      tolgeeProperties.authentication.enabled = true
    }
  }

  @Test
  fun `does not serve an uploaded image with an expired token`() {
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)

    val token =
      jwtService.emitTicket(
        userAccount!!.id,
        JwtService.TicketType.IMG_ACCESS,
        5000,
        mapOf("fileName" to image.filenameWithExtension),
      )

    moveCurrentDate(Duration.ofSeconds(10))
    performGet("/uploaded-images/${image.filenameWithExtension}?token=$token").andIsUnauthorized
  }

  @Test
  fun `does not serve an uploaded image with a token issued for another image`() {
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)
    val otherImage = imageUploadService.store(screenshotFile, userAccount!!, null)

    val token =
      jwtService.emitTicket(
        userAccount!!.id,
        JwtService.TicketType.IMG_ACCESS,
        5000,
        mapOf("fileName" to image.filenameWithExtension),
      )

    performGet("/uploaded-images/${otherImage.filenameWithExtension}?token=$token").andIsNotFound
  }

  @Test
  fun getFile() {
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)

    val token =
      jwtService.emitTicket(
        userAccount!!.id,
        JwtService.TicketType.IMG_ACCESS,
        5000,
        mapOf("fileName" to image.filenameWithExtension),
      )

    val storedImage =
      performGet("/uploaded-images/${image.filename}.png?token=$token")
        .andIsOk
        .andReturn()
        .response.contentAsByteArray

    assertThat(storedImage).isEqualTo(fileStorage.readFile("uploadedImages/" + image.filename + ".png"))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun upload() {
    performStoreImage().andPrettyPrint.andIsCreated.andAssertThatJson {
      node("filename").isString.satisfies {
        val path = "uploadedImages/" + it + ".png"
        assertThat(fileStorage.readFile(path).size).isCloseTo(5538, Offset.offset(500))
      }
      node("requestFilename").isString.satisfies {
        val parts = it.split("?token=")
        val auth = jwtService.validateTicket(parts[1], JwtService.TicketType.IMG_ACCESS)
        assertThat(auth.data?.get("fileName")).isEqualTo(parts[0])
      }
    }
  }
}
