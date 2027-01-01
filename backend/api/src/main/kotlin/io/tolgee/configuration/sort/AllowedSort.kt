package io.tolgee.configuration.sort

/**
 * Names the properties clients may sort the annotated [org.springframework.data.domain.Pageable] by.
 *
 * List only values the caller can read in the response.
 *
 * `id` and the properties of the parameter's default sort are always allowed.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class AllowedSort(
  vararg val properties: String,
)

/**
 * Turns the check of sort properties off for an endpoint that ignores the client's sort, or maps it to a fixed set of
 * columns itself. Never use it when the sort reaches a repository query as the client sent it.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class EndpointHandlesSort
