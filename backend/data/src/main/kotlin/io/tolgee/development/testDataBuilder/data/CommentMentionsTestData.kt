package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import java.util.Date

class CommentMentionsTestData(
  isPublic: Boolean = true,
) : BaseTestData("anna", "mentions") {
  val tom: UserAccountBuilder =
    root.addUserAccount {
      username = "tom.novak@mentions.test"
      name = "Tom Novak"
    }
  val vera: UserAccountBuilder =
    root.addUserAccount {
      username = "vera@mentions.test"
      name = "Vera Viewer"
    }
  val clara: UserAccountBuilder =
    root.addUserAccount {
      username = "clara@mentions.test"
      name = "Clara Contributor"
    }
  val zed: UserAccountBuilder =
    root.addUserAccount {
      username = "zed@mentions.test"
      name = "Zed Stranger"
    }

  lateinit var greeting: KeyBuilder
  lateinit var greetingEn: TranslationBuilder

  init {
    user.name = "Anna Owner"
    projectBuilder.apply {
      self.public = isPublic
      addPermission {
        user = tom.self
        type = ProjectPermissionType.TRANSLATE
      }
      addPermission {
        user = vera.self
        type = ProjectPermissionType.VIEW
      }
      addContribution(clara.self)
      greeting = addKey("greeting") { greetingEn = addTranslation("en", "Hello") }
    }
  }

  fun addOrganizationMemberWithoutBaseAccess(): UserAccountBuilder {
    val otto =
      root.addUserAccount {
        username = "otto@mentions.test"
        name = "Otto Member"
      }
    userAccountBuilder.defaultOrganizationBuilder.apply {
      self.basePermission.type = ProjectPermissionType.NONE
      addRole {
        user = otto.self
        type = OrganizationRoleType.MEMBER
      }
    }
    return otto
  }

  fun addGermanOnlyViewer(): UserAccountBuilder {
    val german =
      projectBuilder
        .addLanguage {
          tag = "de"
          name = "German"
        }.self
    val lena = root.addUserAccount { username = "lena@mentions.test" }
    projectBuilder.addPermission {
      user = lena.self
      type = ProjectPermissionType.VIEW
      viewLanguages = mutableSetOf(german)
    }
    return lena
  }

  fun addGermanTranslator(): UserAccountBuilder {
    val german =
      projectBuilder
        .addLanguage {
          tag = "de"
          name = "German"
        }.self
    val gerd = root.addUserAccount { username = "gerd@mentions.test" }
    projectBuilder.addPermission {
      user = gerd.self
      type = ProjectPermissionType.TRANSLATE
      translateLanguages = mutableSetOf(german)
      viewLanguages = mutableSetOf(german)
    }
    return gerd
  }

  fun addDisabledThreadParticipant(): UserAccountBuilder {
    val dora =
      root.addUserAccount {
        username = "dora@mentions.test"
        disabledAt = Date()
      }
    projectBuilder.addPermission {
      user = dora.self
      type = ProjectPermissionType.TRANSLATE
    }
    greetingEn.addComment {
      author = dora.self
      text = "Is this final?"
    }
    return dora
  }
}
