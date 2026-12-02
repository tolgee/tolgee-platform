package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty
import org.springframework.boot.context.properties.NestedConfigurationProperty

@DocProperty(
  prefix = "tolgee.git",
  description = "Settings of the Git integration, which pushes translations to Git repositories.",
  displayName = "Git",
)
class GitProperties {
  @NestedConfigurationProperty
  var github: GitHubAppProperties = GitHubAppProperties()
}

@DocProperty(
  prefix = "tolgee.git.github",
  description =
    "The GitHub App Tolgee uses to push to GitHub repositories. " +
      "GitHub is offered in the Git integration only when all of these properties are set.",
  displayName = "GitHub App",
)
class GitHubAppProperties {
  @DocProperty(description = "App ID of the GitHub App.")
  var appId: String? = null

  @DocProperty(
    description = "The name of the GitHub App as it appears in its public link, `https://github.com/apps/<slug>`.",
  )
  var appSlug: String? = null

  @DocProperty(
    description =
      "Private key of the GitHub App in PEM format, as downloaded from GitHub. " +
        "Line breaks can be written as `\\n`.",
  )
  var privateKey: String? = null

  @DocProperty(description = "Client ID of the GitHub App.")
  var clientId: String? = null

  @DocProperty(description = "A client secret of the GitHub App.")
  var clientSecret: String? = null

  fun isConfigured(): Boolean {
    return listOf(appId, appSlug, privateKey, clientId, clientSecret).none { it.isNullOrBlank() }
  }
}
