package io.tolgee.service.security.passkey

import java.util.Base64

internal fun ByteArray.toBase64Url(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

internal fun String.fromBase64Url(): ByteArray = Base64.getUrlDecoder().decode(this)

internal fun String.fromBase64UrlOrNull(): ByteArray? = runCatching { fromBase64Url() }.getOrNull()
