package io.tolgee.mcp

import io.modelcontextprotocol.server.McpServer
import io.modelcontextprotocol.server.McpStatelessSyncServer
import io.modelcontextprotocol.spec.McpSchema
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.mcp.tools.McpToolRegistrar
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.oauth2.OAuth2BearerChallengeProvider
import io.tolgee.util.VersionProvider
import jakarta.annotation.PreDestroy
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import tools.jackson.databind.ObjectMapper
import java.util.Optional

/**
 * Serves one MCP endpoint per [McpEndpoint], each with two tool lists. An OAuth client (and a client that has not
 * logged in yet, which will most likely log in through OAuth) gets only the tools an OAuth token can run; see
 * [McpToolRegistrar]. Every other credential gets the endpoint's full list.
 */
@Configuration
class McpConfig {
  private val servers = mutableListOf<McpStatelessSyncServer>()

  @Bean
  fun mcpRouterFunction(
    versionProvider: VersionProvider,
    toolsProviders: List<McpToolsProvider>,
    authenticationFacade: AuthenticationFacade,
    objectMapper: ObjectMapper,
  ): RouterFunction<ServerResponse> {
    val transports =
      McpEndpoint.entries.map { endpoint ->
        val fullTransport = createTransport(endpoint)
        val oauthTransport = createTransport(endpoint)
        val createRegistrar = { server: McpStatelessSyncServer, oauthOnly: Boolean ->
          McpToolRegistrar(server, oauthOnly, endpoint, objectMapper)
        }
        servers.add(createServer(fullTransport, versionProvider, toolsProviders, oauthOnly = false, createRegistrar))
        servers.add(createServer(oauthTransport, versionProvider, toolsProviders, oauthOnly = true, createRegistrar))
        fullTransport to oauthTransport
      }

    return RouterFunction { request ->
      transports
        .map { (full, oauth) -> transportFor(authenticationFacade, full, oauth).routerFunction.route(request) }
        .firstOrNull { it.isPresent } ?: Optional.empty()
    }
  }

  @PreDestroy
  fun closeServers() {
    servers.forEach { runCatching { it.close() } }
    servers.clear()
  }

  private fun transportFor(
    authenticationFacade: AuthenticationFacade,
    fullTransport: WebMvcStatelessServerTransport,
    oauthTransport: WebMvcStatelessServerTransport,
  ): WebMvcStatelessServerTransport {
    if (authenticationFacade.isOAuthTokenAuth || !authenticationFacade.isAuthenticated) return oauthTransport
    return fullTransport
  }

  private fun createTransport(endpoint: McpEndpoint): WebMvcStatelessServerTransport {
    return WebMvcStatelessServerTransport
      .builder()
      .messageEndpoint(endpoint.path)
      .build()
  }

  private fun createServer(
    transport: WebMvcStatelessServerTransport,
    versionProvider: VersionProvider,
    toolsProviders: List<McpToolsProvider>,
    oauthOnly: Boolean,
    createRegistrar: (McpStatelessSyncServer, Boolean) -> McpToolRegistrar,
  ): McpStatelessSyncServer {
    val server =
      McpServer
        .sync(transport)
        .serverInfo("tolgee", versionProvider.version)
        .capabilities(
          McpSchema.ServerCapabilities
            .builder()
            .tools(false)
            .build(),
        ).immediateExecution(true)
        .validateToolInputs(false)
        .build()

    val registrar = createRegistrar(server, oauthOnly)
    toolsProviders.forEach { it.register(registrar) }

    return server
  }

  @Bean
  fun mcpAuthChallengeFilter(
    challengeProvider: OAuth2BearerChallengeProvider,
    objectMapper: ObjectMapper,
    tolgeeProperties: TolgeeProperties,
  ): FilterRegistrationBean<McpAuthChallengeFilter> {
    val registration =
      FilterRegistrationBean(McpAuthChallengeFilter(challengeProvider, objectMapper, tolgeeProperties.authentication))
    registration.addUrlPatterns("/mcp/*")
    return registration
  }
}
