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

  @NestedConfigurationProperty
  var gitlab: GitLabProperties = GitLabProperties()
}

@DocProperty(
  prefix = "tolgee.git.gitlab",
  description = "Settings for pushing to GitLab repositories, which users connect with an access token.",
  displayName = "GitLab",
)
class GitLabProperties {
  @DocProperty(
    description =
      "Whether the address of a self-managed GitLab may resolve to a local or private network address. " +
        "Enable it when your GitLab runs in the same private network as Tolgee.\n\n" +
        ":::warning\n" +
        "Keep this disabled on public and multi-tenant servers. Anyone able to connect a repository " +
        "could otherwise reach internal services.\n" +
        ":::\n\n",
  )
  var allowLocalAddresses: Boolean = false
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
