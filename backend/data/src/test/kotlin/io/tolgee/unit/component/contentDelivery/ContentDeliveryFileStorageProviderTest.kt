package io.tolgee.unit.component.contentDelivery

import io.tolgee.component.contentDelivery.ContentDeliveryFileStorageProvider
import io.tolgee.component.fileStorage.AzureFileStorageFactory
import io.tolgee.component.fileStorage.S3FileStorageFactory
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class ContentDeliveryFileStorageProviderTest {
  private val properties = TolgeeProperties()
  private val s3FileStorageFactory = mock<S3FileStorageFactory>()
  private val azureFileStorageFactory = mock<AzureFileStorageFactory>()
  private val provider = ContentDeliveryFileStorageProvider(properties, s3FileStorageFactory, azureFileStorageFactory)

  @Test
  fun `the server default storage keeps the unpinned client`() {
    properties.contentDelivery.storage.s3.bucketName = "server-bucket"

    provider.getContentStorageWithDefaultClient()

    verify(s3FileStorageFactory).create(properties.contentDelivery.storage.s3)
    verify(s3FileStorageFactory, never()).createSsrfSafe(any(), any())
  }

  @Test
  fun `the server default Azure storage keeps the unpinned client`() {
    properties.contentDelivery.storage.azure.connectionString = "server-connection-string"
    properties.contentDelivery.storage.azure.containerName = "server-container"

    provider.getContentStorageWithDefaultClient()

    verify(azureFileStorageFactory).create(properties.contentDelivery.storage.azure)
    verify(azureFileStorageFactory, never()).createSsrfSafe(any(), any())
  }

  @Test
  fun `a project Azure storage is created with the configured local address setting`() {
    val config = properties.contentDelivery.storage.azure
    properties.contentDelivery.storage.allowLocalAddresses = true

    provider.getStorage(config)

    verify(azureFileStorageFactory).createSsrfSafe(config, true)
    verify(azureFileStorageFactory, never()).create(any())
  }
}
