package io.tolgee.component.fileStorage

import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.contentDelivery.S3Config
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import org.springframework.stereotype.Component

@Component
class S3FileStorageFactory(
  private val ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider,
) {
  fun create(config: S3Config): S3FileStorage = createStorage(config, S3ClientProvider(config))

  fun createSsrfSafe(
    config: S3Config,
    allowLocalAddresses: Boolean,
  ): S3FileStorage {
    requireExplicitCredentials(config)
    val dnsResolver = ssrfSafeRequestFactoryProvider.validatingResolver(allowLocalAddresses)
    return createStorage(config, S3ClientProvider(config, dnsResolver))
  }

  // Without keys, S3ClientProvider signs with the server's own AWS credentials, which must never reach a
  // user-supplied endpoint.
  private fun requireExplicitCredentials(config: S3Config) {
    if (config.accessKey.isNullOrBlank()) throw BadRequestException(Message.S3_ACCESS_KEY_REQUIRED)
    if (config.secretKey.isNullOrBlank()) throw BadRequestException(Message.S3_SECRET_KEY_REQUIRED)
  }

  private fun createStorage(
    config: S3Config,
    clientProvider: S3ClientProvider,
  ): S3FileStorage {
    val bucketName = config.bucketName ?: throw RuntimeException("Bucket name for S3 storage is not set")
    return S3FileStorage(
      bucketName = bucketName,
      path = config.path,
      s3 = clientProvider.provide(),
      publicRead = config.publicRead,
    )
  }
}
