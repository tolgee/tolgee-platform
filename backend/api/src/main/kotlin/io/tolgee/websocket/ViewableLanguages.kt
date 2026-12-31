package io.tolgee.websocket

sealed interface ViewableLanguages {
  data object All : ViewableLanguages

  data class Only(
    val tags: Set<String>,
  ) : ViewableLanguages
}
