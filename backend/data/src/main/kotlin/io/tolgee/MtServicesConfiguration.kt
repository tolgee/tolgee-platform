package io.tolgee

import com.google.api.gax.rpc.FixedHeaderProvider
import com.google.cloud.NoCredentials
import com.google.cloud.translate.Translate
import com.google.cloud.translate.TranslateOptions
import io.tolgee.component.secretsProxy.SecretsProxyAwsInterceptor
import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.translate.TranslateClient
import java.net.URI

@Configuration
class MtServicesConfiguration(
  private val tolgeeProperties: TolgeeProperties,
  private val secretsProxyMatcher: SecretsProxyMatcher,
) {
  private val googleMachineTranslationProperties get() = tolgeeProperties.machineTranslation.google
  private val awsMachineTranslationProperties get() = tolgeeProperties.machineTranslation.aws

  @Bean
  fun getGoogleTranslationService(): Translate? {
    if (googleMachineTranslationProperties.useSecretsProxy) {
      return TranslateOptions
        .newBuilder()
        .setHost(secretsProxyMatcher.routeUrl(SecretsProxyMatcher.ROUTE_GOOGLE_TRANSLATE))
        .setCredentials(NoCredentials.getInstance())
        .setHeaderProvider(FixedHeaderProvider.create(SecretsProxyMatcher.HEADER, secretsProxyMatcher.secret))
        .build()
        .service
    }
    if (googleMachineTranslationProperties.apiKey != null) {
      // setApiKey is deprecated for some reason, but we don't care,
      // since there is no reason in the docs
      @Suppress("DEPRECATION")
      return TranslateOptions
        .newBuilder()
        .setApiKey(googleMachineTranslationProperties.apiKey)
        .build()
        .service
    }
    return null
  }

  @Bean
  fun getAwsTranslationService(): TranslateClient? {
    if (awsMachineTranslationProperties.useSecretsProxy) {
      return TranslateClient
        .builder()
        .endpointOverride(URI(secretsProxyMatcher.routeUrl(SecretsProxyMatcher.ROUTE_AWS_TRANSLATE)))
        .credentialsProvider(AnonymousCredentialsProvider.create())
        .region(Region.of(awsMachineTranslationProperties.region))
        .overrideConfiguration { it.addExecutionInterceptor(SecretsProxyAwsInterceptor(secretsProxyMatcher)) }
        .build()
    }
    val chain =
      when (
        awsMachineTranslationProperties.accessKey.isNullOrEmpty() ||
          awsMachineTranslationProperties.secretKey.isNullOrEmpty()
      ) {
        true -> DefaultCredentialsProvider.builder().build()
        false ->
          StaticCredentialsProvider.create(
            AwsBasicCredentials.create(
              awsMachineTranslationProperties.accessKey,
              awsMachineTranslationProperties.secretKey,
            ),
          )
      }

    return TranslateClient
      .builder()
      .credentialsProvider(chain)
      .region(Region.of(awsMachineTranslationProperties.region))
      .build()
  }
}
