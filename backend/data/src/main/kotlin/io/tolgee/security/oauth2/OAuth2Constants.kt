/**
 * Copyright (C) 2026 Tolgee s.r.o. and contributors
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

package io.tolgee.security.oauth2

import io.tolgee.mcp.McpConstants

object OAuth2Constants {
  /** Project-selection sentinel: not narrowed to any project subset (still bounded by live permissions). */
  const val ALL_PROJECTS = "*"

  /** The HTTP authentication scheme an OAuth access token, and Tolgee's own JWT, arrive under. */
  const val BEARER_PREFIX = "Bearer "

  const val BROWSER_EXTENSION_CLIENT_ID = "tolgee-browser-extension"
  const val CLI_CLIENT_ID = "tolgee-cli"

  // Each id is the URL its vendor serves the document at; the source is where the vendor states it.
  // https://claude.com/docs/connectors/building/authentication
  const val CLAUDE_CODE_CLIENT_ID = "https://claude.ai/oauth/claude-code-client-metadata"

  // claude.ai on the web, Desktop and mobile; the document itself, redirecting to the callback the page above names
  const val CLAUDE_CLIENT_ID = "https://claude.ai/oauth/mcp-oauth-client-metadata"

  // https://code.visualstudio.com/api/extension-guides/ai/mcp
  const val VS_CODE_CLIENT_ID = "https://vscode.dev/oauth/client-metadata.json"

  // The document itself, the Insiders twin of the one above
  const val VS_CODE_INSIDERS_CLIENT_ID = "https://insiders.vscode.dev/oauth/client-metadata.json"

  // https://github.com/openai/codex/blob/main/codex-rs/rmcp-client/src/oauth_client_registration.rs
  const val CODEX_CLIENT_ID = "https://chatgpt.com/oauth/codex/client.json"

  // The document itself, served by zed.dev
  const val ZED_CLIENT_ID = "https://zed.dev/oauth/client-metadata.json"

  // https://github.com/Kilo-Org/kilocode/blob/main/packages/opencode/src/kilocode/mcp/client-metadata.ts
  const val KILO_CLIENT_ID = "https://kilo.ai/docs/oauth/kilo/client.json"

  val DEFAULT_VERIFIED_CLIENT_IDS =
    listOf(
      CLAUDE_CODE_CLIENT_ID,
      CLAUDE_CLIENT_ID,
      VS_CODE_CLIENT_ID,
      VS_CODE_INSIDERS_CLIENT_ID,
      CODEX_CLIENT_ID,
      ZED_CLIENT_ID,
      KILO_CLIENT_ID,
    )

  /**
   * Where the published Tolgee Tools extension receives the authorization code: the Chrome Web Store build, then the
   * Firefox add-on. Both ids are pinned in the extension's manifest, so these never change between releases.
   */
  const val OFFICIAL_CHROME_EXTENSION_REDIRECT_URI = "https://hacnbapajkkfohnonhbmegojnddagfnj.chromiumapp.org/"
  const val OFFICIAL_FIREFOX_EXTENSION_REDIRECT_URI =
    "https://e262e73e8cbdd8d796b491acfa20a501bfc7b9c0.extensions.allizom.org/"

  val OFFICIAL_BROWSER_EXTENSION_REDIRECT_URIS =
    listOf(OFFICIAL_CHROME_EXTENSION_REDIRECT_URI, OFFICIAL_FIREFOX_EXTENSION_REDIRECT_URI)

  const val AUTHORIZE_PATH = "/oauth2/authorize"
  const val TOKEN_PATH = "/oauth2/token"
  const val REVOKE_PATH = "/oauth2/revoke"

  const val CONSENT_PAGE_PATH = "/oauth2/consent"

  const val AUTHORIZATION_SERVER_METADATA_PATH = "/.well-known/oauth-authorization-server"

  const val PROTECTED_RESOURCE_METADATA_PREFIX = "/.well-known/oauth-protected-resource"

  const val PROTECTED_RESOURCE_METADATA_PATH = PROTECTED_RESOURCE_METADATA_PREFIX + McpConstants.DEVELOPER_ENDPOINT_PATH

  const val LINGUIST_PROTECTED_RESOURCE_METADATA_PATH =
    PROTECTED_RESOURCE_METADATA_PREFIX + McpConstants.LINGUIST_ENDPOINT_PATH
}
