package io.tolgee.model.views

/** Language lists are comma-separated ids; an empty list means all languages. */
interface WorkRecipientRowView {
  val userId: Long
  val organizationRole: Int?
  val permissionId: Long?
  val permissionType: String?
  val scopes: String?
  val editLanguages: String?
  val stateLanguages: String?
  val viewLanguages: String?
  val summaryFrequency: String
}
