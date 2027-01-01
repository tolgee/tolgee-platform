package io.tolgee.controllers

import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.AbstractControllerTest
import io.tolgee.util.InMemoryFileStorage
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header

@SpringBootTest
@AutoConfigureMockMvc
class ImageStorageControllerTest : AbstractControllerTest() {
  @BeforeEach
  fun setup() {
    tolgeeProperties.authentication.securedImageRetrieval = false
  }

  @AfterEach
  fun cleanup() {
    tolgeeProperties.authentication.securedImageRetrieval = null
    (fileStorage as InMemoryFileStorage).clear()
  }

  @ParameterizedTest
  @CsvSource(
    "avatars, avatars, a.png, image/png",
    "screenshots, screenshots, a.png, image/png",
    "screenshots, screenshots, a.jpg, image/jpeg",
    "uploaded-images, uploadedImages, a.png, image/png",
    "avatars, avatars, a.html, application/octet-stream",
    "screenshots, screenshots, a.svg, application/octet-stream",
    "uploaded-images, uploadedImages, a, application/octet-stream",
  )
  fun `stored file is never served as a page`(
    urlPrefix: String,
    storageFolder: String,
    fileName: String,
    expectedContentType: String,
  ) {
    fileStorage.storeFile("$storageFolder/$fileName", "<script>alert(1)</script>".toByteArray())

    mvc
      .perform(get("/$urlPrefix/$fileName").header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8"))
      .andIsOk
      .andExpect(header().string("Content-Type", expectedContentType))
      .andExpect(header().string("X-Content-Type-Options", "nosniff"))
      .andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"))
  }
}
