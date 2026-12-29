package io.tolgee.api.v2.controllers.notification

import io.swagger.v3.oas.annotations.Hidden
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.component.FrontendUrlProvider
import io.tolgee.dtos.request.notification.SummaryUnsubscribeRequest
import io.tolgee.openApiDocs.OpenApiHideFromPublicDocs
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.notification.summary.SummaryUnsubscribeService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(SummaryUnsubscribeService.PATH)
@Tag(name = "Notifications", description = "Manipulates notification settings")
class SummaryUnsubscribeController(
  private val summaryUnsubscribeService: SummaryUnsubscribeService,
  private val frontendUrlProvider: FrontendUrlProvider,
) {
  @PostMapping(consumes = [MediaType.APPLICATION_JSON_VALUE])
  @Operation(
    summary = "Stop the summary email",
    description = "Uses the link from the List-Unsubscribe header of the summary email, so no sign-in is needed",
  )
  @OpenApiHideFromPublicDocs
  @RateLimited(limit = UNSUBSCRIBES_PER_MINUTE, refillDurationInMs = 60_000)
  fun unsubscribeFromSummaryEmail(
    @RequestParam token: String,
    @RequestBody @Valid request: SummaryUnsubscribeRequest,
  ) {
    summaryUnsubscribeService.unsubscribe(token, request.reason, request.otherText)
  }

  /**
   * RFC 8058: mail clients send `List-Unsubscribe=One-Click` as a form, or no body at all.
   * No @RateLimited: these POSTs come from the shared servers of Gmail or Yahoo, so one IP stands for many people.
   */
  @PostMapping
  @Hidden
  fun unsubscribeWithOneClick(
    @RequestParam token: String,
  ) {
    summaryUnsubscribeService.unsubscribe(token, reason = null, otherText = null)
  }

  /** Mail scanners and link previews open links with GET on their own, so a GET must not unsubscribe. */
  @GetMapping
  @Hidden
  fun openPage(
    @RequestParam token: String,
  ): ResponseEntity<Unit> {
    return ResponseEntity
      .status(HttpStatus.FOUND)
      .location(URI(frontendUrlProvider.getSummaryUnsubscribeUrl(token)))
      .build()
  }

  companion object {
    private const val UNSUBSCRIBES_PER_MINUTE = 10
  }
}
