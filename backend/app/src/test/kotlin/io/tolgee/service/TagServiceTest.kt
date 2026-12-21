/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.service

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.TagsTestData
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.key.Key
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@Transactional
class TagServiceTest : AbstractSpringTest() {
  @Test
  fun `deletes just unused tags on batch delete`() {
    val tagsTestData = TagsTestData()
    testDataService.saveTestData(tagsTestData.root)
    tagService.deleteAllByKeyIdIn(listOf(tagsTestData.existingTagKey.id))
    entityManager.flush()
    entityManager.clear()
    assertThat(tagService.find(tagsTestData.existingTag2.id)).isNotNull
    assertThat(tagService.find(tagsTestData.existingTag.id)).isNull()
  }

  @Test
  fun `rejects a new tag with an empty name`() {
    val tagsTestData = TagsTestData()
    testDataService.saveTestData(tagsTestData.root)

    assertThrows<BadRequestException> { tagService.tagKey(tagsTestData.noTagKey, "") }
    assertThat(tagService.getAllFromProject(tagsTestData.projectBuilder.self.id).map { it.name }).doesNotContain("")
  }

  @Test
  fun `deletes many keys fast enough`() {
    val tagsTestData = TagsTestData()
    tagsTestData.generateVeryLotOfData()
    testDataService.saveTestData(tagsTestData.root)
    entityManager.flush()
    entityManager.clear()
    val start = System.currentTimeMillis()
    val ids =
      tagsTestData.root.data.projects
        .flatMap { it.data.keys.map { it.self.id } }
    tagService.deleteAllByKeyIdIn(ids)
    entityManager.flush()
    val time = System.currentTimeMillis() - start
    assertThat(time).isLessThan(20000)
  }

  @Test
  fun `updates tags without concurrent modification`() {
    val tagsTestData = TagsTestData()
    testDataService.saveTestData(tagsTestData.root)
    entityManager.flush()
    entityManager.clear()

    val key = entityManager.find(Key::class.java, tagsTestData.existingTagKey.id)
    tagService.updateTags(key, listOf("existing tag 2"))
    entityManager.flush()
    entityManager.clear()

    val updatedKey = entityManager.find(Key::class.java, tagsTestData.existingTagKey.id)
    val tagNames = updatedKey.keyMeta?.tags?.map { it.name } ?: emptyList()

    assertThat(tagNames).containsExactly("existing tag 2")
    assertThat(tagService.find(tagsTestData.existingTag.id)).isNull()
    assertThat(tagService.find(tagsTestData.existingTag2.id)).isNotNull()
  }
}
