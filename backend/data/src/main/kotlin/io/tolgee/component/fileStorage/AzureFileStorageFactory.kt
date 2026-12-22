package io.tolgee.component.fileStorage

import com.azure.core.http.HttpClient
import com.azure.core.http.netty.NettyAsyncHttpClientBuilder
import com.azure.storage.blob.BlobContainerClient
import com.azure.storage.blob.BlobServiceClientBuilder
import io.netty.resolver.AddressResolver
import io.netty.resolver.AddressResolverGroup
import io.netty.resolver.InetNameResolver
import io.netty.util.concurrent.EventExecutor
import io.netty.util.concurrent.Promise
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.InvalidConnectionStringException
import io.tolgee.model.contentDelivery.AzureBlobConfig
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.springframework.stereotype.Component
import java.net.InetAddress
import java.net.InetSocketAddress
import reactor.netty.http.client.HttpClient as ReactorHttpClient

@Component
class AzureFileStorageFactory(
  private val urlSecurity: UrlSecurity,
  private val ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider,
) {
  fun create(config: AzureBlobConfig): AzureBlobFileStorage {
    val builder = parseConnectionString(config.connectionString)
    return AzureBlobFileStorage(buildContainerClient(config, builder))
  }

  fun createSsrfSafe(
    config: AzureBlobConfig,
    allowLocalAddresses: Boolean,
  ): AzureBlobFileStorage {
    if (allowLocalAddresses) return create(config)
    val builder = parseConnectionString(config.connectionString).httpClient(pinnedHttpClient)
    val containerClient = buildContainerClient(config, builder)
    // Reactor Netty connects to a host given as an IP address without asking the client's resolver.
    urlSecurity.validateUrl(containerClient.accountUrl)
    return AzureBlobFileStorage(containerClient)
  }

  private fun buildContainerClient(
    config: AzureBlobConfig,
    builder: BlobServiceClientBuilder,
  ): BlobContainerClient {
    try {
      return builder
        .buildClient()
        .getBlobContainerClient(config.containerName)
    } catch (e: Exception) {
      throw BadRequestException(Message.CANNOT_CREATE_AZURE_STORAGE_CLIENT, e)
    }
  }

  fun resolveEndpoint(config: AzureBlobConfig): String? =
    runCatching { parseConnectionString(config.connectionString).buildClient().accountUrl }.getOrNull()

  private fun parseConnectionString(connectionString: String?): BlobServiceClientBuilder {
    try {
      return BlobServiceClientBuilder().connectionString(connectionString)
    } catch (e: RuntimeException) {
      throw InvalidConnectionStringException(e)
    }
  }

  internal val pinnedHttpClient: HttpClient by lazy {
    val resolver = ValidatingResolverGroup(ssrfSafeRequestFactoryProvider)
    NettyAsyncHttpClientBuilder(ReactorHttpClient.create().resolver(resolver)).build()
  }
}

/** Has no exemption for the operator's proxy: Reactor Netty never asks this resolver for the proxy's own host. */
private class ValidatingResolverGroup(
  private val ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider,
) : AddressResolverGroup<InetSocketAddress>() {
  override fun newResolver(executor: EventExecutor): AddressResolver<InetSocketAddress> =
    object : InetNameResolver(executor) {
      override fun doResolve(
        host: String,
        promise: Promise<InetAddress>,
      ) {
        runCatching { resolveValidated(host).first() }.fold(promise::setSuccess, promise::setFailure)
      }

      override fun doResolveAll(
        host: String,
        promise: Promise<List<InetAddress>>,
      ) {
        runCatching { resolveValidated(host) }.fold(promise::setSuccess, promise::setFailure)
      }
    }.asAddressResolver()

  private fun resolveValidated(host: String) =
    ssrfSafeRequestFactoryProvider.resolveValidated(host, skipAddressRules = false)
}
