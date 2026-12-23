package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.key.Key

class TagActivityTestData : BaseTestData() {
  lateinit var untagged: Key
  lateinit var draft: Key
  lateinit var stable: Key

  init {
    projectBuilder.apply {
      untagged = addKey { name = "untagged" }.self
      draft =
        addKey { name = "draft" }
          .build {
            addTag("draft-1")
            addTag("draft-2")
            addTag("web")
          }.self
      stable = addKey { name = "stable" }.build { addTag("web") }.self
      addKey { name = "namespaced" }.build {
        setNamespace("namespace")
        addTag("draft-1")
      }
    }
  }

  fun addDefaultBranchKey() {
    projectBuilder.apply {
      self.useBranching = true
      addBranch {
        name = "main"
        project = projectBuilder.self
        isDefault = true
      }.build {
        addKey {
          name = "on main"
          branch = self
        }.build { addTag("draft-1") }
      }
    }
  }

  fun addKeysTaggedMany(count: Int) {
    projectBuilder.apply {
      (1..count).forEach { addKey { name = "many $it" }.build { addTag("many") } }
    }
  }
}
