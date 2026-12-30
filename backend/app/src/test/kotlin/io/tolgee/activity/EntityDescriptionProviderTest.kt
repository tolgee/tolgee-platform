package io.tolgee.activity

import io.tolgee.AbstractSpringTest
import io.tolgee.model.key.Key
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class EntityDescriptionProviderTest : AbstractSpringTest() {
  @Autowired
  private lateinit var entityDescriptionProvider: EntityDescriptionProvider

  @Test
  fun `describes a reference which cannot be loaded`() {
    val inSession =
      executeInNewTransaction {
        entityDescriptionProvider.getDescriptionWithRelations(entityManager.getReference(Key::class.java, MISSING_ID))
      }
    assertThat(inSession!!.entityId).isEqualTo(MISSING_ID)
    assertThat(inSession.relations).isEmpty()

    val detached = executeInNewTransaction { entityManager.getReference(Key::class.java, MISSING_ID) }
    assertThat(entityDescriptionProvider.getDescriptionWithRelations(detached)!!.entityId).isEqualTo(MISSING_ID)
  }

  companion object {
    private const val MISSING_ID = -42L
  }
}
