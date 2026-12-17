package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.Language
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.ProjectPermissionType
import java.util.Date

class FindReplaceTestData(
  protectDefaultBranch: Boolean = false,
) : BaseTestData() {
  lateinit var german: Language
  lateinit var viewer: UserAccount
  lateinit var germanTranslator: UserAccount

  init {
    projectBuilder.build {
      german = addGerman().self
      if (protectDefaultBranch) {
        self.useBranching = true
        addBranch {
          name = "main"
          isDefault = true
          isProtected = true
        }
      }
      addKey { name = "a-dog" }.build {
        addTranslation("en", "The Dog and the dog")
        addTranslation("de", "Der Hund")
      }
      addKey { name = "b-percent" }.build { addTranslation("en", "50% off_now") }
      addKey { name = "c-cat" }.build { addTranslation("en", "A cat") }
      addKey { name = "d-dog-food" }.build { addTranslation("en", "dog food") }
      addKey { name = "e-wildcard" }.build { addTranslation("en", "50 percent off now") }
      addKey {
        name = "f-deleted-dog"
        deletedAt = Date()
      }.build { addTranslation("en", "deleted dog") }
      val featureBranch = addBranch { name = "feature" }.self
      addKey {
        name = "h-branch-dog"
        branch = featureBranch
      }.build { addTranslation("en", "branch dog") }
    }
    root.apply {
      viewer = addUserAccount { username = "viewer" }.self
      germanTranslator = addUserAccount { username = "german-translator" }.self
    }
    projectBuilder.addPermission {
      user = viewer
      type = ProjectPermissionType.VIEW
    }
    projectBuilder.addPermission {
      user = germanTranslator
      type = ProjectPermissionType.TRANSLATE
      translateLanguages = mutableSetOf(german)
    }
  }
}
