package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import org.springframework.jdbc.core.JdbcTemplate

@InternalController(["internal/e2e-data/comment-mentions"])
class CommentMentionsE2eDataController(
  private val jdbcTemplate: JdbcTemplate,
) : AbstractE2eDataController() {
  private lateinit var current: CommentMentionsTestData

  override val testData: TestDataBuilder
    get() {
      val data = CommentMentionsTestData()
      data.greetingEn.addComment {
        author = data.user
        text = "$TOM_TOKEN, is this formal enough? $DELETED_TOKEN"
      }
      current = data
      return data.root
    }

  override fun afterTestDataStored(data: TestDataBuilder) {
    jdbcTemplate.update(
      "update translation_comment set text = replace(text, ?, ?) where translation_id = ?",
      TOM_TOKEN,
      "@[user:${current.tom.self.id}]",
      current.greetingEn.self.id,
    )
  }

  companion object {
    private const val TOM_TOKEN = "@[user:TOM]"
    private const val DELETED_TOKEN = "@[user:999999999]"
  }
}
