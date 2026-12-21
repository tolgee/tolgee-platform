package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.converter.AttestedCredentialDataConverter
import com.webauthn4j.converter.util.ObjectConverter
import com.webauthn4j.data.attestation.authenticator.RSACOSEKey
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier
import io.tolgee.constants.Message
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class PasskeyRs256Test : AbstractPasskeyTest() {
  private val attestedCredentialDataConverter = AttestedCredentialDataConverter(ObjectConverter())

  @Test
  fun `registers a passkey with an RS256 key`() {
    register(Rs256PasskeyAuthenticator())

    val stored = passkeyRepository.findAllByUserAccountId(user.id).single()
    val coseKey = attestedCredentialDataConverter.convert(stored.attestedCredentialData).coseKey
    coseKey.assert.isInstanceOf(RSACOSEKey::class.java)
    coseKey.algorithm.assert.isEqualTo(COSEAlgorithmIdentifier.RS256)
  }

  @Test
  fun `signs in with an RS256 passkey`() {
    val authenticator = Rs256PasskeyAuthenticator()
    register(authenticator)

    val response =
      mapper.readTree(
        performPost("/api/public/passkey/login", loginAssertion(authenticator)).andIsOk.andGetContentAsString,
      )

    jwtService.validateToken(response["accessToken"].asString()).let {
      it.assert.matches({ auth -> auth.isSuperToken }, "super token")
      it.principal.id.assert
        .isEqualTo(user.id)
    }
  }

  @Test
  fun `generates a super token with an RS256 passkey`() {
    val authenticator = Rs256PasskeyAuthenticator()
    register(authenticator)
    useNonSuperToken()

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion(authenticator)))
      .andIsOk
      .andAssertThatJson {
        node("accessToken").isString.satisfies({ token ->
          jwtService.validateToken(token).assert.matches({ it.isSuperToken }, "super token")
        })
      }
  }

  @Test
  fun `rejects an RS256 assertion with a tampered signature`() {
    val authenticator = Rs256PasskeyAuthenticator()
    register(authenticator)

    val assertion = loginAssertion(authenticator).withResponseField("signature", randomBase64Url())

    performPost("/api/public/passkey/login", assertion)
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }
}
