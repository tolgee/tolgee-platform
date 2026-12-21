package io.tolgee.component.fileStorage

import com.azure.core.http.HttpClient
import com.azure.core.http.netty.NettyAsyncHttpClientBuilder
import com.azure.storage.blob.BlobServiceClient
import com.azure.storage.blob.BlobServiceClientBuilder
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.InvalidConnectionStringException
import io.tolgee.model.contentDelivery.AzureBlobConfig
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.springframework.stereotype.Component
import reactor.netty.http.client.HttpClient as ReactorHttpClient

@Component
class AzureFileStorageFactory(
  private val urlSecurity: UrlSecurity,
  private val ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider,
) {
  fun create(config: AzureBlobConfig): AzureBlobFileStorage {
    val serviceClient = buildClient(parseConnectionString(config.connectionString))
    return createStorage(serviceClient, config)
  }

  fun createSsrfSafe(
    config: AzureBlobConfig,
    allowLocalAddresses: Boolean,
  ): AzureBlobFileStorage {
    if (allowLocalAddresses) return create(config)
    val serviceClient = buildClient(parseConnectionString(config.connectionString).httpClient(pinnedHttpClient))
    // Netty connects to an endpoint given as an IP address without asking the resolver.
    urlSecurity.validateUrl(serviceClient.accountUrl)
    return createStorage(serviceClient, config)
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

  private fun buildClient(builder: BlobServiceClientBuilder): BlobServiceClient =
    failingAsCannotCreateClient { builder.buildClient() }

  private fun createStorage(
    serviceClient: BlobServiceClient,
    config: AzureBlobConfig,
  ) = failingAsCannotCreateClient { AzureBlobFileStorage(serviceClient.getBlobContainerClient(config.containerName)) }

  private fun <T> failingAsCannotCreateClient(create: () -> T): T =
    try {
      create()
    } catch (e: Exception) {
      throw BadRequestException(Message.CANNOT_CREATE_AZURE_STORAGE_CLIENT, e)
    }

  private val pinnedHttpClient: HttpClient by lazy {
    val resolving = ReactorHttpClient.create().resolver(ssrfSafeRequestFactoryProvider.validatingNettyResolverGroup())
    NettyAsyncHttpClientBuilder(resolving).build()
  }
}
