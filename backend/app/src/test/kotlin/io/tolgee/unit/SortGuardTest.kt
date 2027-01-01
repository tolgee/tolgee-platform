package io.tolgee.unit

import io.tolgee.ExceptionHandlers
import io.tolgee.configuration.sort.AllowedSort
import io.tolgee.configuration.sort.EndpointHandlesSort
import io.tolgee.configuration.sort.SortGuardConfiguration
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.data.web.SortDefault
import org.springframework.data.web.config.EnableSpringDataWebSupport
import org.springframework.mock.web.MockServletContext
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext
import org.springframework.web.servlet.config.annotation.EnableWebMvc

class SortGuardTest {
  private val context =
    AnnotationConfigWebApplicationContext().apply {
      servletContext = MockServletContext()
      register(TestConfig::class.java)
    }

  private lateinit var mvc: MockMvc

  @BeforeEach
  fun setup() {
    context.refresh()
    mvc = MockMvcBuilders.webAppContextSetup(context).build()
  }

  @AfterEach
  fun close() = context.close()

  @ParameterizedTest
  @ValueSource(
    strings = [
      "/plain?sort=other",
      "/plain?sort=name",
      "/plain?sort=id&sort=other,desc",
      "/plain?sort=id,other,desc",
      "/allowed?sort=other",
      "/allowed?sort=author.other",
      "/allowed?sort=NAME",
      "/defaults?sort=other",
      "/sort?sort=other",
    ],
  )
  fun `refuses a property the endpoint does not allow`(url: String) {
    mvc.get(url).andExpect {
      status { isBadRequest() }
      jsonPath("$.code") { value("unknown_sort_property") }
    }
  }

  @ParameterizedTest
  @ValueSource(
    strings = [
      "/plain",
      "/plain?sort=id,desc",
      "/allowed?sort=name,desc&sort=id",
      "/allowed?sort=author.name",
      "/defaults",
      "/defaults?sort=tag&sort=base,desc",
      "/page-default?sort=createdAt",
      "/handled?sort=whatever",
      "/sort?sort=id",
    ],
  )
  fun `accepts allowed properties, the default sort and id`(url: String) {
    mvc.get(url).andExpect { status { isOk() } }
  }

  @Test
  fun `keeps the order the client asked for`() {
    mvc.get("/allowed?sort=name,desc&sort=id").andExpect { content { string("name: DESC,id: ASC") } }
  }

  @Configuration
  @EnableWebMvc
  @EnableSpringDataWebSupport
  @Import(SortGuardConfiguration::class, TestController::class)
  class TestConfig {
    @Bean
    fun exceptionHandlers() = ExceptionHandlers(mock(), mock())
  }

  @RestController
  class TestController {
    @GetMapping("/plain")
    fun plain(pageable: Pageable) = pageable.sort.toString()

    @GetMapping("/allowed")
    fun allowed(
      @AllowedSort("name", "author.name") pageable: Pageable,
    ) = pageable.sort.toString()

    @GetMapping("/defaults")
    fun defaults(
      @SortDefault("base") @SortDefault(sort = ["tag"]) pageable: Pageable,
    ) = pageable.sort.toString()

    @GetMapping("/page-default")
    fun pageDefault(
      @PageableDefault(sort = ["createdAt"]) pageable: Pageable,
    ) = pageable.sort.toString()

    @GetMapping("/handled")
    fun handled(
      @EndpointHandlesSort pageable: Pageable,
    ) = pageable.sort.toString()

    @GetMapping("/sort")
    fun sort(sort: Sort) = sort.toString()
  }
}
