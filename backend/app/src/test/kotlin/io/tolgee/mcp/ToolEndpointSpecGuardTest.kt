package io.tolgee.mcp

import io.tolgee.security.McpGuardTestAnnotation
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.BypassEmailVerification
import io.tolgee.security.authorization.IsGlobalRoute
import io.tolgee.security.authorization.UseDefaultPermissions
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.web.bind.annotation.RequestMapping

class ToolEndpointSpecGuardTest {
  @Test
  fun `buildSpec fails on a security annotation the MCP mirror does not handle`() {
    assertThatThrownBy { buildSpec(Fixture::withUnhandledAnnotation, "test_op") }
      .hasMessageContaining("BypassEmailVerification")
      .hasMessageContaining("McpRequestContext")
  }

  @Test
  fun `buildSpec accepts a method with only handled annotations`() {
    assertThatCode { buildSpec(Fixture::withHandledAnnotations, "test_op") }
      .doesNotThrowAnyException()
  }

  @Test
  fun `buildSpec fails on an unhandled annotation carried by a composed annotation`() {
    assertThatThrownBy { buildSpec(Fixture::withComposedUnhandledAnnotation, "test_op") }
      .hasMessageContaining("McpGuardTestAnnotation")
      .hasMessageContaining("McpRequestContext")
  }

  @Test
  fun `buildSpec marks a twin under an organization path as an organization route`() {
    assertThat(buildSpec(OrganizationFixture::get, "test_op").isOrganizationRoute).isTrue()
    assertThat(buildSpec(Fixture::withHandledAnnotations, "test_op").isOrganizationRoute).isFalse()
  }

  @Suppress("unused")
  @RequestMapping("/v2/organizations/{organizationId:[0-9]+}/things")
  private class OrganizationFixture {
    @AllowApiAccess
    @UseDefaultPermissions
    fun get() {}
  }

  @Retention(AnnotationRetention.RUNTIME)
  @Target(AnnotationTarget.FUNCTION)
  @McpGuardTestAnnotation
  private annotation class ComposedWithUnhandled

  @Suppress("unused")
  private class Fixture {
    @AllowApiAccess
    @IsGlobalRoute
    @BypassEmailVerification
    fun withUnhandledAnnotation() {}

    @AllowApiAccess
    @IsGlobalRoute
    fun withHandledAnnotations() {}

    @AllowApiAccess
    @IsGlobalRoute
    @ComposedWithUnhandled
    fun withComposedUnhandledAnnotation() {}
  }
}
