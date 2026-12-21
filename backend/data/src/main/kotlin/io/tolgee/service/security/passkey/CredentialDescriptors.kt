package io.tolgee.service.security.passkey

import io.tolgee.dtos.security.passkey.CredentialDescriptorJson
import io.tolgee.model.passkey.UserPasskey

internal const val PUBLIC_KEY_CREDENTIAL_TYPE = "public-key"

internal fun UserPasskey.toCredentialDescriptor() =
  CredentialDescriptorJson(
    type = PUBLIC_KEY_CREDENTIAL_TYPE,
    id = credentialId.toBase64Url(),
    transports = transports,
  )
