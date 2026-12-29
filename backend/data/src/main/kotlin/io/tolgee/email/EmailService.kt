/**
 * Copyright (C) 2024 Tolgee s.r.o. and contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.tolgee.email

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.dtos.misc.EmailAttachment
import jakarta.annotation.PostConstruct
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.ApplicationContext
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.thymeleaf.TemplateEngine
import org.thymeleaf.context.Context
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext
import java.util.Locale

@Service
class EmailService(
  private val applicationContext: ApplicationContext,
  private val tolgeeProperties: TolgeeProperties,
  private val mailSender: JavaMailSender,
  private val emailGlobalVariablesProvider: EmailGlobalVariablesProvider,
  @Qualifier("emailTemplateEngine") private val templateEngine: TemplateEngine,
) {
  @PostConstruct
  fun validateSmtpConfiguration() {
    if (tolgeeProperties.smtp.host != null && tolgeeProperties.smtp.from == null) {
      throw IllegalStateException(
        "SMTP host is configured but 'tolgee.smtp.from' is missing. " +
          "See https://docs.tolgee.io/platform/self_hosting/configuration#smtp",
      )
    }
  }

  private val smtpFrom
    get() =
      tolgeeProperties.smtp.from
        ?: throw IllegalStateException(
          "SMTP sender is not configured. " +
            "See https://docs.tolgee.io/platform/self_hosting/configuration#smtp",
        )

  fun sendEmailTemplate(
    recipient: String,
    template: String,
    locale: Locale,
    properties: Map<String, Any> = mapOf(),
    attachments: List<EmailAttachment> = listOf(),
    subject: String? = null,
    bcc: Array<String>? = null,
    replyTo: String? = null,
  ) {
    sendEmailTemplate(recipient, template, locale, properties, attachments, subject, bcc, replyTo, headers = mapOf())
  }

  fun sendEmailTemplate(
    recipient: String,
    template: String,
    locale: Locale,
    properties: Map<String, Any> = mapOf(),
    attachments: List<EmailAttachment> = listOf(),
    subject: String? = null,
    bcc: Array<String>? = null,
    replyTo: String? = null,
    headers: Map<String, String>,
  ) {
    val globalVariables = emailGlobalVariablesProvider()
    val context = Context(locale, properties)
    context.setVariables(globalVariables)

    // Required because we're outside of Spring MVC here
    // Otherwise, bean resolution does not work for some reason
    val tec = ThymeleafEvaluationContext(applicationContext, null)
    context.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME, tec)

    val html = templateEngine.process(template, context)
    val subject = subject ?: extractEmailTitle(html)
    sendEmail(recipient, subject, html, attachments, bcc, replyTo, headers)
  }

  fun sendEmail(
    recipient: String,
    subject: String,
    contents: String,
    attachments: List<EmailAttachment> = listOf(),
    bcc: Array<String>? = null,
    replyTo: String? = null,
    headers: Map<String, String> = mapOf(),
  ) {
    val message = mailSender.createMimeMessage()
    val helper = MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8")

    helper.setFrom(smtpFrom)
    helper.setTo(recipient)
    helper.setSubject(subject)
    helper.setText(contents, true)
    if (!bcc.isNullOrEmpty()) {
      helper.setBcc(bcc)
    }
    replyTo?.let {
      helper.setReplyTo(it)
    }
    attachments.forEach { helper.addAttachment(it.name, it.inputStreamSource) }
    headers.forEach { (name, value) -> message.setHeader(name, value) }

    mailSender.send(message)
  }

  private fun extractEmailTitle(html: String): String {
    return REGEX_TITLE.find(html)?.groupValues?.get(1)
      ?: throw IllegalStateException("Email template must have a title tag!")
  }

  companion object {
    private val REGEX_TITLE = Regex("<title>(.+?)</title>")
  }
}
