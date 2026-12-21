package io.tolgee.configuration

import io.tolgee.security.OriginalConnection
import org.apache.catalina.Pipeline
import org.apache.catalina.connector.Request
import org.apache.catalina.connector.Response
import org.apache.catalina.valves.RemoteIpValve
import org.apache.catalina.valves.ValveBase
import org.springframework.boot.tomcat.TomcatServerCustomizer
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory
import org.springframework.boot.web.server.WebServerFactoryCustomizer
import org.springframework.stereotype.Component

/**
 * [OriginalConnectionValve] must run before Tomcat's `RemoteIpValve`, which rewrites the remote address and
 * `X-Forwarded-For`. Spring Boot adds that valve on Kubernetes ahead of the engine valves, so it is moved behind them.
 */
@Component
class OriginalConnectionValveCustomizer : WebServerFactoryCustomizer<TomcatServletWebServerFactory> {
  override fun customize(factory: TomcatServletWebServerFactory) {
    factory.addEngineValves(OriginalConnectionValve())
    factory.addServerCustomizers(
      TomcatServerCustomizer { server ->
        server.findServices().forEach { moveRemoteIpValvesToEnd(it.container.pipeline) }
      },
    )
  }

  /** `removeValve` destroys the valve, so a copy goes back in. */
  private fun moveRemoteIpValvesToEnd(pipeline: Pipeline) {
    pipeline.valves.filterIsInstance<RemoteIpValve>().forEach {
      pipeline.removeValve(it)
      pipeline.addValve(copyOf(it))
    }
  }

  private fun copyOf(valve: RemoteIpValve) =
    RemoteIpValve().apply {
      hostHeader = valve.hostHeader
      isChangeLocalName = valve.isChangeLocalName
      httpServerPort = valve.httpServerPort
      httpsServerPort = valve.httpsServerPort
      portHeader = valve.portHeader
      isChangeLocalPort = valve.isChangeLocalPort
      internalProxies = valve.internalProxies
      protocolHeader = valve.protocolHeader
      protocolHeaderHttpsValue = valve.protocolHeaderHttpsValue
      proxiesHeader = valve.proxiesHeader
      remoteIpHeader = valve.remoteIpHeader
      requestAttributesEnabled = valve.requestAttributesEnabled
      trustedProxies = valve.trustedProxies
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
