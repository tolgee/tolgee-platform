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
import io.tolgee.testing.assert
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import jakarta.mail.internet.MimeMultipart
import org.assertj.core.api.AbstractStringAssert
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.ArgumentCaptor
import org.mockito.Captor
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig
import java.util.Locale

@ExtendWith(MockitoExtension::class)
@SpringJUnitConfig(EmailService::class, EmailTemplateConfig::class, EmailTemplateTestConfig::class)
class EmailServiceTest {
  @Autowired
  private lateinit var tolgeeProperties: TolgeeProperties

  @MockitoBean
  private lateinit var mailSender: JavaMailSender

  @MockitoBean
  private lateinit var emailGlobalVariablesProvider: EmailGlobalVariablesProvider

  @Autowired
  private lateinit var emailService: EmailService

  @Captor
  private lateinit var emailCaptor: ArgumentCaptor<MimeMessage>

  @BeforeEach
  fun beforeEach() {
    val sender = JavaMailSenderImpl()
    tolgeeProperties.smtp.from = "Tolgee Test <robomouse+test@tolgee.test>"
    whenever(mailSender.createMimeMessage()).let {
      val msg = sender.createMimeMessage()
      it.thenReturn(msg)
    }

    whenever(emailGlobalVariablesProvider.invoke()).thenReturn(
      mapOf(
        "isCloud" to true,
        "instanceQualifier" to "Tolgee",
        "backendUrl" to "https://tolgee.test",
      ),
    )
  }

  @Test
  fun `it sends a rendered email with variables and ICU strings processed`() {
    emailService.sendEmailTemplate("test@tolgee.text", "test-email", Locale.ENGLISH, TEST_PROPERTIES)
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email.subject.assert.isEqualTo("Test email (written with React Email)")
    email.allRecipients
      .asList()
      .assert
      .singleElement()
      .asString()
      .isEqualTo("test@tolgee.text")

    email
      .assertContents()
      .contains("Testing ICU strings -- test!!")
      .contains("Value of `testVar`: <span>test!!</span>")
      .contains("<span>Was `testVar` equal to &quot;meow&quot; : </span><span>no</span>")
      // Makes sure tag handling works as expected
      .contains(
        "Powered by <a href=\"https://tolgee.io\" style=\"color:inherit;text-decoration-line:underline\" " +
          "target=\"_blank\">Tolgee</a>",
      )
      // Makes sure resources have been added as expected
      .contains("<img src=\"https://tolgee.test/static/emails/")
      // Header is taken from variable
      .contains("Test header from var")
      // Might be a bit brittle but does the trick for now.
      .doesNotContain(" th:")
      .doesNotContain(" data-th")
      // All default values have been replaced
      .doesNotContain("[DEFAULT]")
  }

  @Test
  fun `it correctly processes conditional blocks`() {
    // FWIW this is very close to just testing Thymeleaf itself, but it serves as a sanity check for the template itself
    emailService.sendEmailTemplate("test@tolgee.text", "test-email", Locale.ENGLISH, TEST_PROPERTIES_MEOW)
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email
      .assertContents()
      .contains("Testing ICU strings -- meow")
      .contains("Value of `testVar`: <span>meow</span>")
      .contains("<span>Was `testVar` equal to &quot;meow&quot; : </span><span>yes</span>")
  }

  @Test
  fun `it correctly processes foreach blocks`() {
    // FWIW this is very close to just testing Thymeleaf itself, but it serves as a sanity check for the template itself
    emailService.sendEmailTemplate("test@tolgee.text", "test-email", Locale.ENGLISH, TEST_PROPERTIES_MEOW)
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email
      .assertContents()
      .contains("Plain test: <span>Name #1</span>")
      .contains("<span>ICU test: Name #1</span>")
      .contains("Plain test: <span>Name #2</span>")
      .contains("<span>ICU test: Name #2</span>")
      .contains("Plain test: <span>Name #3</span>")
      .contains("<span>ICU test: Name #3</span>")
  }

  @Test
  fun `it is not vulnerable to injection`() {
    emailService.sendEmailTemplate("test@tolgee.text", "test-email", Locale.ENGLISH, TEST_PROPERTIES_INJECT)
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email
      .assertContents()
      .doesNotContain("<a href=\"https://pwned.example.com\">")
      .contains("&lt;a href=&quot;https://pwned.example.com&quot;")
      .doesNotContain("pwn49")
      .contains("pwn[[\${7*7}]]")
      .contains(
        "Tagged <b>&lt;a href=&quot;https://pwned.example.com&quot;&gt;totally legit text&lt;/a&gt;pwn&#91;&#91;\${7*7}]]</b>",
      )
  }

  @Test
  fun `default template renders with content and header`() {
    emailService.sendEmailTemplate(
      "test@tolgee.test",
      "default",
      Locale.ENGLISH,
      mapOf(
        "header" to "Important Update",
        "content" to "<p>Your project has been updated.</p>",
        "recipientName" to "Alice",
      ),
      subject = "Project Update",
    )
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email.subject.assert.isEqualTo("Project Update")
    email
      .assertContents()
      // Header is rendered
      .contains("Important Update")
      // Content is injected as HTML
      .contains("<p>Your project has been updated.</p>")
      // Personalized greeting branch is taken (recipientName is set)
      // Note: the i18n key 'email-greetings' uses {username} as ICU param
      .doesNotContain("Hello!")
      // Signature
      .contains("Kind Regards,")
      // No unresolved Thymeleaf attributes
      .doesNotContain(" th:")
      .doesNotContain(" data-th")
      .doesNotContain("[DEFAULT]")
  }

  @Test
  fun `default template renders generic greeting without recipientName`() {
    emailService.sendEmailTemplate(
      "test@tolgee.test",
      "default",
      Locale.ENGLISH,
      mapOf(
        "content" to "Some notification text.",
      ),
      subject = "Notification",
    )
    verify(mailSender).send(emailCaptor.capture())

    emailCaptor.value
      .assertContents()
      // Falls back to generic greeting
      .contains("Hello!")
      .doesNotContain("Hello Alice")
      .doesNotContain(" th:")
      .doesNotContain(" data-th")
      .doesNotContain("[DEFAULT]")
  }

  @Test
  fun `registration-confirm template renders for signup`() {
    emailService.sendEmailTemplate(
      "test@tolgee.test",
      "registration-confirm",
      Locale.ENGLISH,
      mapOf(
        "recipientName" to "bob@example.com",
        "confirmUrl" to "https://app.tolgee.io/verify/123/abc",
        "isSignup" to true,
      ),
    )
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email.subject.assert.isEqualTo("Confirm your account")
    email
      .assertContents()
      // Greeting with username
      .contains("Hello bob@example.com")
      // Welcome text shown for signup
      .contains("Welcome and thank you for creating an account!")
      // Confirm email text
      .contains("To start using Tolgee, you need to confirm your email.")
      // CTA button
      .contains("Confirm my email")
      // Confirmation URL in link
      .contains("https://app.tolgee.io/verify/123/abc")
      // Enjoy your stay
      .contains("enjoy your experience")
      // Signature
      .contains("Kind Regards,")
      // No unresolved Thymeleaf
      .doesNotContain(" th:")
      .doesNotContain(" data-th")
      .doesNotContain("[DEFAULT]")
  }

  @Test
  fun `non-ASCII subject is encoded with the standard UTF-8 charset name`() {
    emailService.sendEmailTemplate(
      "test@tolgee.test",
      "default",
      Locale.ENGLISH,
      mapOf("content" to "Some notification text."),
      subject = "Your 🐁 trial will expire tomorrow",
    )
    verify(mailSender).send(emailCaptor.capture())

    val email = emailCaptor.value
    email
      .getHeader("Subject")
      .single()
      .assert
      .startsWith("=?UTF-8?")
    email.subject.assert.isEqualTo("Your 🐁 trial will expire tomorrow")
  }

  @ParameterizedTest
  @ValueSource(strings = ["łukasz@tolgee.test", "test@tołgee.test"])
  fun `it does not send to a recipient the mail library would turn into another address`(recipient: String) {
    sendDefaultEmail(recipient)
    verify(mailSender, never()).send(any<MimeMessage>())
  }

  @Test
  fun `it leaves out only the bcc recipients the mail library would turn into another address`() {
    sendDefaultEmail("test@tolgee.test", bcc = arrayOf("łukasz@tolgee.test", "bcc@tolgee.test"))
    verify(mailSender).send(emailCaptor.capture())

    emailCaptor.value.allRecipients
      .map { it.toString() }
      .assert
      .containsExactly("test@tolgee.test", "bcc@tolgee.test")
  }

  @Test
  fun `it sends to an ASCII address with a non-ASCII display name`() {
    sendDefaultEmail("Łukasz <test@tolgee.test>")
    verify(mailSender).send(emailCaptor.capture())

    val recipient = emailCaptor.value.allRecipients.single() as InternetAddress
    recipient.address.assert.isEqualTo("test@tolgee.test")
    recipient.personal.assert.isEqualTo("Łukasz")
  }

  private fun sendDefaultEmail(
    recipient: String,
    bcc: Array<String>? = null,
  ) {
    emailService.sendEmailTemplate(
      recipient,
      "default",
      Locale.ENGLISH,
      mapOf("content" to "Some notification text."),
      subject = "Notification",
      bcc = bcc,
    )
  }

  private fun MimeMessage.assertContents(): AbstractStringAssert<*> {
    return this.content
      .let { it as MimeMultipart }
      .let { it.getBodyPart(0).content as MimeMultipart }
      .let { it.getBodyPart(0).content as String }
      .assert
  }

  companion object {
    private val TEST_PROPERTIES =
      mapOf(
        "testVar" to "test!!",
        "testList" to
          listOf(
            mapOf("name" to "Name #1"),
            mapOf("name" to "Name #2"),
            mapOf("name" to "Name #3"),
          ),
        "tolgee" to "Tolgee",
        "header" to "Test header from var",
      )

    private val TEST_PROPERTIES_MEOW =
      mapOf(
        "testVar" to "meow",
        "testList" to
          listOf(
            mapOf("name" to "Name #1"),
            mapOf("name" to "Name #2"),
            mapOf("name" to "Name #3"),
          ),
      )

    private val TEST_PROPERTIES_INJECT =
      mapOf(
        "testVar" to "<a href=\"https://pwned.example.com\">totally legit text</a>pwn[[\${7*7}]]",
        "testList" to emptyList<Void>(),
      )
  }
}
