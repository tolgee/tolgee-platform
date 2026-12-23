package io.tolgee.api.v2.controllers.tags

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.TagsTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import jakarta.persistence.EntityManagerFactory
import org.hibernate.SessionFactory
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import kotlin.time.measureTime

class TagsControllerComplexOperationTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: TagsTestData

  @Autowired
  lateinit var entityManagerFactory: EntityManagerFactory

  @BeforeEach
  fun setup() {
    testData = TagsTestData()
    testData.addNamespacedKey()
    projectSupplier = { testData.projectBuilder.self }
  }

  @AfterEach
  fun clean() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `tag filtered by tag`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTag" to listOf("existing tag"),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "new tag"),
        (null to "no tag key") to listOf("other tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
        // branched key keeps untouched
        (null to "branch key") to listOf("existing tag 2"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filterTag works with wildcard filtered by tag`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTag" to listOf("existing*"),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "new tag"),
        (null to "no tag key") to listOf("other tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "new tag"),
        (null to "branch key") to listOf("existing tag 2"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `tag filtered by tag not`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTagNot" to listOf("existing tag"),
        "tagOther" to listOf("other tag"),
        "tagFiltered" to listOf("new tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "other tag"),
        (null to "no tag key") to listOf("new tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "new tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filterTagNot works with wildcard filtered by tag`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTagNot" to listOf("existing*"),
        "tagOther" to listOf("other tag"),
        "tagFiltered" to listOf("new tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "other tag"),
        (null to "no tag key") to listOf("new tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun untags() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTag" to listOf("existing tag"),
        "untagFiltered" to listOf("existing tag"),
        "untagOther" to listOf("existing tag 2"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag 2"),
        (null to "no tag key") to listOf(),
        (null to "existing tag key 2") to listOf(),
        (null to "branch key") to listOf("existing tag 2"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `untags with wildcards`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTag" to listOf("existing tag"),
        "untagFiltered" to listOf("existing*"),
        "untagOther" to listOf("ex*2"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test"),
        (null to "no tag key") to listOf(),
        (null to "existing tag key 2") to listOf(),
        (null to "branch key") to listOf("existing tag 2"),
      ),
    )
    tagService.find(project, "existing tag").assert.isNull()
    tagService.find(project, "existing tag 2").assert.isNotNull
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `untag wildcards match only tags that existed before the operation`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeys" to listOf(mapOf("name" to "test key")),
        "tagFiltered" to listOf("existing tag 3"),
        "untagFiltered" to listOf("existing*"),
      ),
    ).andIsOk

    assertKeyTags(mapOf((null to "test key") to listOf("test", "existing tag 3")))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `combines key and tag filters`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeys" to listOf("no tag key", "test key", "existing tag key 2").map { mapOf("name" to it) },
        "filterKeysNot" to listOf(mapOf("name" to "existing tag key 2")),
        "filterTag" to listOf("existing*"),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "new tag"),
        (null to "no tag key") to listOf("other tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
        ("namespace" to "namespaced key") to listOf("existing tag", "other tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filterKeys respects the namespace and ignores the name when there is an id`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeys" to
          listOf(
            mapOf("name" to "namespaced key"),
            mapOf("name" to "no tag key", "namespace" to "namespace"),
            mapOf("id" to testData.existingTagKey.id, "name" to "existing tag key 2"),
          ),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "new tag"),
        (null to "no tag key") to listOf("other tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
        ("namespace" to "namespaced key") to listOf("existing tag", "other tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filterKeysNot with a namespace does not exclude the same name without a namespace`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeysNot" to listOf(mapOf("name" to "no tag key", "namespace" to "namespace")),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(mapOf((null to "no tag key") to listOf("new tag")))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `tag filtered by key`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeys" to
          listOf(
            mapOf(
              "id" to testData.existingTagKey.id,
            ),
            mapOf(
              "name" to testData.noTagKey.name,
              "namespace" to null,
            ),
            mapOf(
              "name" to "namespaced key",
              "namespace" to "namespace",
            ),
          ),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "new tag"),
        (null to "no tag key") to listOf("new tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
        ("namespace" to "namespaced key") to listOf("existing tag", "new tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `tag filtered by key not`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeysNot" to
          listOf(
            mapOf(
              "id" to testData.existingTagKey.id,
            ),
            mapOf(
              "name" to testData.noTagKey.name,
              "namespace" to null,
            ),
            mapOf(
              "name" to "namespaced key",
              "namespace" to "namespace",
            ),
          ),
        "tagFiltered" to listOf("other tag"),
        "tagOther" to listOf("new tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "new tag"),
        (null to "no tag key") to listOf("new tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
        ("namespace" to "namespaced key") to listOf("existing tag", "new tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it doesnt take forever`() {
    testData.generateVeryLotOfData()
    saveAndPrepare()

    val time =
      measureTime {
        performProjectAuthPut(
          "tag-complex",
          mapOf(
            "filterTag" to listOf("tag from*"),
            "tagFiltered" to listOf("new tag"),
            "tagOther" to listOf("other tag"),
          ),
        ).andIsOk
      }

    time.inWholeSeconds.assert.isLessThan(30)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `works when nothing matched`() {
    saveAndPrepare()

    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterTag" to listOf("oh no it doesnt exist"),
        "tagFiltered" to listOf("new tag"),
        "tagOther" to listOf("other tag"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2", "other tag"),
        (null to "no tag key") to listOf("other tag"),
        (null to "existing tag key 2") to listOf("existing tag 2", "other tag"),
        ("namespace" to "namespaced key") to listOf("existing tag", "other tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `handles thousands of filter keys in fewer than 100 statements`() {
    testData.generateVeryLotOfData()
    saveAndPrepare()
    val notInProject = (1..5000).map { mapOf("name" to "not in project $it", "namespace" to "namespace") }
    val inProject = (1..999).map { mapOf("name" to "test key from lot of $it") }

    val statements =
      countStatements {
        performProjectAuthPut(
          "tag-complex",
          mapOf(
            "filterKeysNot" to notInProject + inProject,
            "tagFiltered" to listOf("not extracted"),
            "tagOther" to listOf("production"),
            "untagOther" to listOf("tag from lot of 1"),
          ),
        ).andIsOk
      }

    statements.assert.isLessThan(100)
    assertKeyTags(
      mapOf(
        (null to "test key from lot of 1") to listOf("tag from lot of 2", "production"),
        (null to "test key from lot of 999") to listOf("tag from lot of 2", "production"),
        (null to "test key from lot of 1000") to listOf("tag from lot of 1", "tag from lot of 2", "not extracted"),
        (null to "no tag key") to listOf("not extracted"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `does not touch keys in the trash`() {
    testData.existingTagKey.deletedAt = currentDateProvider.date
    testData.existingTagKey2.deletedAt = currentDateProvider.date
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf(
        "filterKeys" to listOf(mapOf("id" to testData.existingTagKey.id), mapOf("name" to "no tag key")),
        "tagFiltered" to listOf("new tag"),
        "untagFiltered" to listOf("existing*"),
        "tagOther" to listOf("other tag"),
        "untagOther" to listOf("existing*"),
      ),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "test key") to listOf("test", "existing tag", "existing tag 2"),
        (null to "existing tag key 2") to listOf("existing tag 2"),
        (null to "no tag key") to listOf("new tag"),
        ("namespace" to "namespaced key") to listOf("other tag"),
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `empty key filters match nothing and exclude nothing`() {
    saveAndPrepare()
    performProjectAuthPut(
      "tag-complex",
      mapOf("filterKeys" to listOf<Any>(), "tagFiltered" to listOf("a"), "tagOther" to listOf("b")),
    ).andIsOk
    performProjectAuthPut(
      "tag-complex",
      mapOf("filterKeysNot" to listOf<Any>(), "tagFiltered" to listOf("c"), "tagOther" to listOf("d")),
    ).andIsOk

    assertKeyTags(
      mapOf(
        (null to "no tag key") to listOf("b", "c"),
        ("namespace" to "namespaced key") to listOf("existing tag", "b", "c"),
      ),
    )
  }

  private fun saveAndPrepare() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  private fun countStatements(fn: () -> Unit): Long {
    val statistics = entityManagerFactory.unwrap(SessionFactory::class.java).statistics
    statistics.isStatisticsEnabled = true
    val before = statistics.prepareStatementCount
    fn()
    return statistics.prepareStatementCount - before
  }

  fun assertKeyTags(map: Map<Pair<String?, String>, List<String>>) {
    executeInNewTransaction {
      val projectKeys = projectService.get(project.id).keys
      map.forEach { (namespaceAndKey, tags) ->
        val key = projectKeys.find { it.name == namespaceAndKey.second && it.namespace?.name == namespaceAndKey.first }
        (key?.keyMeta?.tags?.map { it.name } ?: emptySet()).assert.containsExactlyInAnyOrder(*tags.toTypedArray())
      }
    }
  }
}
