package io.tolgee.configuration

import io.tolgee.testing.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl

class SpaForwardingTest : AbstractControllerTest() {
  @Test
  fun `frontend routes are forwarded to the web app`() {
    listOf(
      "/login",
      "/projects",
      "/projects/1/translations",
      "/organizations/my-org/profile",
      "/accept_invitation/abc-123_x=",
      "/reset_password/YWJj+ZGVm==",
    ).forEach { path ->
      mvc.perform(get(path)).andExpect(forwardedUrl("/"))
    }
  }
}
