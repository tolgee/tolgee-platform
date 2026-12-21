package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty
import io.tolgee.model.contentDelivery.ContentDeliveryPurgingConfig
import org.springframework.boot.context.properties.NestedConfigurationProperty
import kotlin.reflect.full.memberProperties

@DocProperty(prefix = "tolgee.content-delivery.cache-purging")
class ContentDeliveryCachePurgingProperties {
  @NestedConfigurationProperty
  var azureFrontDoor = ContentDeliveryAzureFrontDoorProperties()

  @NestedConfigurationProperty
  var cloudflare = ContentDeliveryCloudflareProperties()

  @NestedConfigurationProperty
  var awsCloudfront = ContentDeliveryAWSCloudFrontProperties()

  @NestedConfigurationProperty
  var bunny = ContentDeliveryBunnyProperties()
}

fun ContentDeliveryCachePurgingProperties.all(): List<ContentDeliveryPurgingConfig> =
  ContentDeliveryCachePurgingProperties::class.memberProperties.mapNotNull {
    it.get(this) as? ContentDeliveryPurgingConfig
  }
