package io.tolgee.configuration

import io.tolgee.security.OriginalConnection
import org.apache.catalina.connector.Request
import org.apache.catalina.connector.Response
import org.apache.catalina.valves.ValveBase
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory
import org.springframework.boot.web.server.WebServerFactoryCustomizer
import org.springframework.core.Ordered
import org.springframework.stereotype.Component

/**
 * Must run before Tomcat's `RemoteIpValve`, which Spring Boot adds on Kubernetes and which rewrites the remote address
 * and `X-Forwarded-For`.
 */
@Component
class OriginalConnectionValveCustomizer :
  WebServerFactoryCustomizer<TomcatServletWebServerFactory>,
  Ordered {
  override fun getOrder(): Int = Ordered.HIGHEST_PRECEDENCE

  override fun customize(factory: TomcatServletWebServerFactory) {
    factory.addEngineValves(OriginalConnectionValve())
  }

  private class OriginalConnectionValve : ValveBase(true) {
    override fun invoke(
      request: Request,
      response: Response,
    ) {
      request.setAttribute(OriginalConnection.REQUEST_ATTRIBUTE, OriginalConnection.of(request))
      next.invoke(request, response)
    }
  }
}
