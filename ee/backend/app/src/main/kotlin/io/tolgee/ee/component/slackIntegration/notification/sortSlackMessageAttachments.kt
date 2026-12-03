package io.tolgee.ee.component.slackIntegration.notification

import com.slack.api.model.Attachment

/** Slack rejects a message with more attachments with the `too_many_attachments` error. */
const val MAX_SLACK_MESSAGE_ATTACHMENTS = 100

fun sortAndLimitSlackMessageAttachments(
  languageAttachmentsByPriority: List<Attachment>,
  buttonAttachment: Attachment,
  createHiddenLanguagesAttachment: (hiddenCount: Int) -> Attachment,
): List<Attachment> {
  val slotsBesideButton = MAX_SLACK_MESSAGE_ATTACHMENTS - 1
  if (languageAttachmentsByPriority.size <= slotsBesideButton) {
    return sortLanguageAttachments(languageAttachmentsByPriority) + buttonAttachment
  }

  val slotsBesideButtonAndHiddenLanguages = slotsBesideButton - 1
  val shownLanguageAttachments =
    languageAttachmentsByPriority
      .sortedByDescending { isBaseLanguageAttachment(it) }
      .take(slotsBesideButtonAndHiddenLanguages)
  val hiddenCount = languageAttachmentsByPriority.size - shownLanguageAttachments.size

  return sortLanguageAttachments(shownLanguageAttachments) +
    createHiddenLanguagesAttachment(hiddenCount) +
    buttonAttachment
}

private fun sortLanguageAttachments(attachments: List<Attachment>): List<Attachment> =
  attachments.sortedWith(
    compareByDescending<Attachment> { isBaseLanguageAttachment(it) }.thenBy { getLanguageName(it) },
  )

private fun isBaseLanguageAttachment(attachment: Attachment) = attachment.blocks[0].toString().contains("(base)")

private fun getLanguageName(attachment: Attachment): String {
  val textBlock = attachment.blocks[0].toString()
  // Assuming the language name is surrounded by asterisks (e.g., 🇸🇬 *Chinese*)
  return textBlock.substringAfter('*').substringBefore('*').trim()
}
