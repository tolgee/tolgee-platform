package io.tolgee

import io.sentry.Sentry
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.tolgee.Metrics
import io.tolgee.constants.Message
import io.tolgee.dtos.request.validators.ValidationErrorType
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.ErrorException
import io.tolgee.exceptions.ErrorResponseBody
import io.tolgee.exceptions.ErrorResponseTyped
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.OutOfCreditsException
import io.tolgee.exceptions.StreamingUnavailableException
import io.tolgee.security.oauth2.OAuth2BearerChallengeProvider
import io.tolgee.security.ratelimit.RateLimitBlockedException
import io.tolgee.security.ratelimit.RateLimitResponseBody
import io.tolgee.security.ratelimit.RateLimitedException
import io.tolgee.util.Logging
import io.tolgee.util.StreamingResponseBodyProvider
import io.tolgee.util.logger
import jakarta.persistence.EntityNotFoundException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.apache.catalina.connector.ClientAbortException
import org.apache.commons.lang3.exception.ExceptionUtils
import org.hibernate.query.PathException
import org.hibernate.query.sqm.PathElementException
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.transaction.TransactionSystemException
import org.springframework.validation.BindException
import org.springframework.validation.FieldError
import org.springframework.validation.ObjectError
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.async.AsyncRequestTimeoutException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.io.IOException
import java.util.Arrays
import java.util.Collections
import java.util.concurrent.RejectedExecutionException
import java.util.function.Consumer

@RestControllerAdvice
class ExceptionHandlers(
  private val metrics: Metrics,
  private val bearerChallengeProvider: OAuth2BearerChallengeProvider,
) : Logging {
  @ExceptionHandler(MethodArgumentNotValidException::class)
  fun handleValidationExceptions(
    ex: MethodArgumentNotValidException,
  ): ResponseEntity<Map<String, Map<String, String>>> {
    val errors: MutableMap<String, String> = HashMap()
    ex.bindingResult.allErrors.forEach(
      Consumer { error: ObjectError ->
        val fieldName = (error as FieldError).field
        val errorMessage = error.defaultMessage
        errors[fieldName] = errorMessage ?: ""
      },
    )
    return ResponseEntity(
      Collections.singletonMap<String, Map<String, String>>(ValidationErrorType.STANDARD_VALIDATION.name, errors),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException::class)
  fun handleValidationExceptions(ex: MethodArgumentTypeMismatchException): ResponseEntity<ErrorResponseBody> {
    return ResponseEntity(
      ErrorResponseBody(Message.WRONG_PARAM_TYPE.code, listOfNotNull(ex.parameter.parameterName)),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(ValidationException::class)
  fun handleCustomValidationExceptions(
    ex: ValidationException,
  ): ResponseEntity<Map<String, Map<String, List<String>>>> {
    val errors: MutableMap<String, List<String>> = HashMap()
    for (validationError in ex.validationErrors) {
      errors[validationError.message.code] = Arrays.asList(*validationError.parameters)
    }
    return ResponseEntity(
      Collections.singletonMap<String, Map<String, List<String>>>(ValidationErrorType.CUSTOM_VALIDATION.name, errors),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(BindException::class)
  fun handleBindExceptions(ex: BindException): ResponseEntity<MutableMap<String, Map<String, String>>> {
    val errors: MutableMap<String, String> = HashMap()

    ex.bindingResult.allErrors.forEach { error: ObjectError ->
      val fieldName = (error as FieldError).field
      val errorMessage = error.defaultMessage
      errors[fieldName] = errorMessage ?: ""
    }

    return ResponseEntity(
      Collections.singletonMap(ValidationErrorType.STANDARD_VALIDATION.name, errors),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(MissingServletRequestParameterException::class)
  fun handleMissingServletRequestParameterException(
    ex: MissingServletRequestParameterException,
  ): ResponseEntity<Map<String, Map<String, String?>>> {
    val errors = Collections.singletonMap(ex.parameterName, ex.message)
    return ResponseEntity(
      Collections.singletonMap(ValidationErrorType.STANDARD_VALIDATION.name, errors),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(MissingServletRequestPartException::class)
  fun handleMissingServletRequestPartException(
    ex: MissingServletRequestPartException,
  ): ResponseEntity<Map<String, Map<String, String?>>> {
    val errors = Collections.singletonMap(ex.requestPartName, ex.message)
    return ResponseEntity(
      Collections.singletonMap(ValidationErrorType.STANDARD_VALIDATION.name, errors),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ApiResponse(
    responseCode = "400",
    content = [
      Content(
        mediaType = "application/json",
        schema =
          Schema(
            oneOf = [ErrorResponseTyped::class, ErrorResponseBody::class],
            example = """{"code": "you_did_something_wrong", "params": ["something", "wrong"]}""",
          ),
      ),
    ],
  )
  @ApiResponse(
    responseCode = "403",
    content = [
      Content(
        mediaType = "application/json",
        schema =
          Schema(
            oneOf = [ErrorResponseTyped::class, ErrorResponseBody::class],
            example = """{"code": "operation_not_permitted", "params": ["translations.edit"]}""",
          ),
      ),
    ],
  )
  @ApiResponse(
    responseCode = "401",
    content = [
      Content(
        mediaType = "application/json",
        schema =
          Schema(
            oneOf = [ErrorResponseTyped::class, ErrorResponseBody::class],
            example = """{"code": "unauthenticated"}""",
          ),
      ),
    ],
  )
  @ExceptionHandler(ErrorException::class)
  fun handleServerError(
    ex: ErrorException,
    request: HttpServletRequest,
  ): ResponseEntity<ErrorResponseBody> {
    logger.debug("Exception with response status {} caught", ex.httpStatus, ex)
    val builder = ResponseEntity.status(ex.httpStatus)
    bearerChallengeProvider.challengeFor(request, ex.httpStatus)?.let {
      builder.header(HttpHeaders.WWW_AUTHENTICATE, it)
    }
    return builder.body(ex.errorResponseBody)
  }

  @ExceptionHandler(OutOfCreditsException::class)
  fun handleOutOfCredits(ex: OutOfCreditsException): ResponseEntity<ErrorResponseBody> {
    return ResponseEntity
      .status(HttpStatus.BAD_REQUEST)
      .body(ErrorResponseBody(ex.reason.tolgeeMessage.code, null))
  }

  @ExceptionHandler(EntityNotFoundException::class)
  fun handleServerError(ex: EntityNotFoundException?): ResponseEntity<ErrorResponseBody> {
    logger.debug("Entity not found", ex)
    return ResponseEntity(ErrorResponseBody(Message.RESOURCE_NOT_FOUND.code, null), HttpStatus.NOT_FOUND)
  }

  @ApiResponse(
    responseCode = "404",
    content = [
      Content(
        mediaType = "application/json",
        schema =
          Schema(
            oneOf = [ErrorResponseTyped::class, ErrorResponseBody::class],
            example = """{"code": "resource_not_found", "params": null}""",
          ),
      ),
    ],
  )
  @ExceptionHandler(NotFoundException::class)
  fun handleNotFound(ex: NotFoundException): ResponseEntity<ErrorResponseBody> {
    logger.debug(ex.message, ex)
    return ResponseEntity(ErrorResponseBody(ex.msg.code, null), HttpStatus.NOT_FOUND)
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
  fun handleMediaTypeNotSupported(ex: HttpMediaTypeNotSupportedException): ResponseEntity<ErrorResponseBody> {
    return ResponseEntity(
      ErrorResponseBody(Message.UNSUPPORTED_MEDIA_TYPE.code, listOf(ex.contentType?.toString())),
      HttpStatus.UNSUPPORTED_MEDIA_TYPE,
    )
  }

  @ExceptionHandler(MaxUploadSizeExceededException::class)
  fun handleMaxUploadSizeExceeded(ex: MaxUploadSizeExceededException): ResponseEntity<ErrorResponseBody> {
    return ResponseEntity(
      ErrorResponseBody(Message.FILE_TOO_BIG.code, listOf()),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(HttpMessageNotReadableException::class)
  fun handleMessageNotReadable(ex: HttpMessageNotReadableException): ResponseEntity<ErrorResponseBody> {
    val params = ex.rootCause?.message?.let { listOf(it) }
    return ResponseEntity(
      ErrorResponseBody(Message.REQUEST_PARSE_ERROR.code, params),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
  fun handleHttpRequestMethodNotSupported(ex: HttpRequestMethodNotSupportedException): ResponseEntity<Void> {
    logger.debug(ex.message, ex)
    return ResponseEntity(HttpStatus.METHOD_NOT_ALLOWED)
  }

  @ExceptionHandler(InvalidDataAccessApiUsageException::class)
  fun handleInvalidDataAccessApiUsage(
    ex: InvalidDataAccessApiUsageException,
    request: HttpServletRequest,
  ): ResponseEntity<ErrorResponseBody> {
    val sortedByClient = request.getParameter("sort") != null
    if (sortedByClient && ExceptionUtils.getThrowableList(ex).any { it.isUnresolvablePath() }) {
      logger.debug("Unresolvable property in a query", ex)
      return ResponseEntity(
        ErrorResponseBody(Message.UNKNOWN_SORT_PROPERTY.code, null),
        HttpStatus.BAD_REQUEST,
      )
    }
    Sentry.captureException(ex)
    throw ex
  }

  private fun Throwable.isUnresolvablePath() = this is PathElementException || this is PathException

  @ExceptionHandler(RateLimitedException::class)
  fun handleRateLimited(ex: RateLimitedException): ResponseEntity<RateLimitResponseBody> {
    logger.debug("Rate limited", ex)
    val retryAfterSeconds = Math.ceilDiv(ex.retryAfter, 1000)
    return ResponseEntity
      .status(HttpStatus.TOO_MANY_REQUESTS)
      .header(HttpHeaders.RETRY_AFTER, retryAfterSeconds.toString())
      .body(RateLimitResponseBody(Message.RATE_LIMITED, ex.retryAfter, ex.global))
  }

  @ExceptionHandler(RateLimitBlockedException::class)
  fun handleRateLimitBlocked(ex: RateLimitBlockedException): ResponseEntity<Unit> {
    logger.debug("Rate limit blocked (strike {})", ex.strikeCount)
    return ResponseEntity.status(444).build()
  }

  @ExceptionHandler(RejectedExecutionException::class)
  fun handleAsyncCapacityExceeded(
    ex: RejectedExecutionException,
    response: HttpServletResponse,
  ): ResponseEntity<ErrorResponseBody> {
    if (!isStreamingUnavailable(ex)) {
      return handleOtherExceptions(ex)
    }
    logger.debug("Streaming pool saturated, rejecting request", ex)
    return serverBusy(response)
  }

  @ExceptionHandler(AsyncRequestTimeoutException::class)
  fun handleAsyncRequestTimeout(
    ex: AsyncRequestTimeoutException,
    request: HttpServletRequest,
    response: HttpServletResponse,
  ): ResponseEntity<ErrorResponseBody> {
    // A stream that ran and still timed out is a slowness regression, not capacity, and reporting it
    // is the point. Only one that never left the queue is the same condition as a rejection.
    if (request.getAttribute(StreamingResponseBodyProvider.STREAM_STARTED_ATTRIBUTE) != null) {
      return handleOtherExceptions(ex)
    }
    metrics.streamingQueueTimeoutCounter.increment()
    logger.debug("Request timed out waiting for a streaming thread", ex)
    return serverBusy(response)
  }

  private fun isStreamingUnavailable(ex: Throwable): Boolean =
    ExceptionUtils.getThrowableList(ex).any { it is StreamingUnavailableException }

  private fun serverBusy(response: HttpServletResponse): ResponseEntity<ErrorResponseBody> {
    dropStagedStreamingHeaders(response)
    return ResponseEntity
      .status(HttpStatus.SERVICE_UNAVAILABLE)
      .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
      .body(ErrorResponseBody(Message.SERVER_BUSY.code, null))
  }

  /** A caching proxy would key this 503 against the ETag the streaming handler already staged. */
  private fun dropStagedStreamingHeaders(response: HttpServletResponse) {
    if (response.isCommitted) return
    val preserved =
      response.headerNames
        .filterNot { STAGED_STREAMING_HEADERS.contains(it) }
        .associateWith { response.getHeaders(it).toList() }
    try {
      response.reset()
    } catch (e: IllegalStateException) {
      // A stream that started just as the timeout fired can commit between the check above and
      // here. Throwing out of an @ExceptionHandler would replace the 503 with a container 500 page.
      logger.debug("Response committed while answering a streaming timeout", e)
      return
    }
    preserved.forEach { (name, values) -> values.forEach { response.addHeader(name, it) } }
  }

  @ExceptionHandler(NoResourceFoundException::class)
  fun handleNoResourceFound(ex: NoResourceFoundException): ResponseEntity<ErrorResponseBody> {
    logger.debug("No resource found", ex)
    return ResponseEntity(
      ErrorResponseBody(Message.RESOURCE_NOT_FOUND.code, listOf(ex.resourcePath)),
      HttpStatus.NOT_FOUND,
    )
  }

  fun handleBrokenPipe(ex: Throwable): ResponseEntity<ErrorResponseBody> {
    logger.debug("Client aborted: ${ex.javaClass.simpleName}: ${ex.message}")
    return ResponseEntity(HttpStatus.BAD_GATEWAY)
  }

  @ExceptionHandler(Throwable::class)
  fun handleOtherExceptions(ex: Throwable): ResponseEntity<ErrorResponseBody> {
    if (ex is IOException && ex.message?.contains("Broken pipe") == true) {
      return handleBrokenPipe(ex)
    }

    val rootCause = ExceptionUtils.getRootCause(ex)
    if (rootCause is IOException && rootCause.message?.contains("Broken pipe") == true) {
      return handleBrokenPipe(ex)
    }

    Sentry.captureException(ex)
    logger.error(ex.stackTraceToString())
    return ResponseEntity(
      ErrorResponseBody(
        "unexpected_error_occurred",
        listOf(ex::class.java.name),
      ),
      HttpStatus.INTERNAL_SERVER_ERROR,
    )
  }

  @ExceptionHandler
  fun handleTransactionExceptions(
    exception: TransactionSystemException,
    request: HttpServletRequest,
  ): ResponseEntity<ErrorResponseBody> {
    val rootCause = ExceptionUtils.getRootCause(exception)
    if (rootCause is NotFoundException) {
      return handleNotFound(rootCause)
    }
    if (rootCause is BadRequestException) {
      return handleServerError(rootCause, request)
    }
    throw exception
  }

  @ExceptionHandler(ClientAbortException::class)
  fun handleClientAbortException(
    exception: ClientAbortException?,
    request: HttpServletRequest,
  ) {
    val message = "ClientAbortException generated by request {} {} from remote address {} with X-FORWARDED-FOR {}"
    val headerXFF = request.getHeader("X-FORWARDED-FOR")
    logger.warn(message, request.method, request.requestURL, request.remoteAddr, headerXFF)
  }

  companion object {
    private const val RETRY_AFTER_SECONDS = "5"

    private val STAGED_STREAMING_HEADERS =
      sortedSetOf(
        String.CASE_INSENSITIVE_ORDER,
        HttpHeaders.CONTENT_DISPOSITION,
        HttpHeaders.CONTENT_LENGTH,
        HttpHeaders.CONTENT_TYPE,
        HttpHeaders.ETAG,
        HttpHeaders.LAST_MODIFIED,
        "X-Accel-Buffering",
      )
  }
}
