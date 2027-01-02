/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.AdditionalDocsProperties
import io.tolgee.configuration.annotations.DocProperty
import jakarta.validation.constraints.Size
import org.springframework.boot.context.properties.NestedConfigurationProperty

@AdditionalDocsProperties(
  properties = [
    DocProperty(
      name = "userCanCreateProjects",
      description =
        "Whether regular users are allowed to create projects. " +
          "When disabled, only administrators can create projects",
      removedIn = "2.33.0",
      defaultValue = "true",
    ),
    DocProperty(
      name = "createInitialUser",
      description = "If true, Tolgee creates initial user on first start-up.",
      removedIn = "3.31.0",
      removalReason =
        "Presence of this initial account is now expected for Tolgee to operate as expected.\n" +
          "For instance, when authentication is disabled, users are automatically logged in as this admin user.",
      defaultValue = "true",
    ),
    DocProperty(
      name = "ldap.*",
      description = "LDAP-related settings.",
      removedIn = "3.31.0",
      removalReason = "LDAP is no longer supported due to unstable and unmaintained implementation.",
    ),
  ],
)
@DocProperty(
  prefix = "tolgee.authentication",
  description = "Configuration of Tolgee's authentication.",
  displayName = "Authentication",
)
class AuthenticationProperties(
  @E2eRuntimeMutable
  @DocProperty(
    description =
      "Whether authentication is enabled. " +
        "When authentication is disabled, there are no login screen and no permission control. " +
        "Users get automatically logged in as the administrator account of the Tolgee instance. " +
        "This is very useful, when you want to use Tolgee on your local machine, or you just want to test it. ",
    defaultExplanation = "when running with Java directly, `false` when running via Docker.",
  )
  var enabled: Boolean = true,
  @DocProperty(
    description =
      "Secret used to sign JWT authentication tokens with. It will be generated " +
        "automatically, if not provided. You will be fine with 64 characters long random string.\n\n" +
        ":::warning\n" +
        "When running multiple replicas, it is required to set it, or you will be constantly logged out otherwise.\n" +
        ":::\n\n",
  )
  @Size(min = 32)
  var jwtSecret: String? = null,
  @DocProperty(
    description = "Expiration time of generated JWT tokens in milliseconds.",
    defaultExplanation = "= 7 days",
  )
  var jwtExpiration: Long = 7 * 24 * 60 * 60 * 1000,
  @DocProperty(
    description = "Expiration time of generated JWT tokens for superuser in milliseconds.",
    defaultExplanation = "= 8 hours",
  )
  var jwtSuperExpiration: Long = 8 * 60 * 60 * 1000,
  @DocProperty(
    description =
      "Whether to enable Tolgee-native authentication and registration.\n" +
        "When set to `false`, users will only be able to register and login via third-party SSO options (e.g. OAuth).",
  )
  var nativeEnabled: Boolean = true,
  @E2eRuntimeMutable
  @DocProperty(
    description =
      "Whether users are allowed to register on Tolgee.\n" +
        "When set to `false`, existing users must send invites " +
        "to projects to new users for them to be able to register.\n" +
        "When SSO is enabled, users can still register via SSO, " +
        "even if this setting is set to `false`.",
  )
  var registrationsAllowed: Boolean = false,
  @E2eRuntimeMutable
  @DocProperty(
    description =
      "Whether users need to verify their email addresses when creating their account. " +
        "Requires a valid [SMTP configuration](#tolgee-_-smtp).",
  )
  var needsEmailVerification: Boolean = false,
  @DocProperty(
    description =
      "Username of initial user.\n\n" +
        ":::tip\n" +
        "Tolgee will ask for an email instead of a username - don't worry, " +
        "just give it the username specified here.\n" +
        ":::\n\n",
  )
  var initialUsername: String = "admin",
  @DocProperty(
    description =
      "Password of initial user. If unspecified, a random password will be generated " +
        "and stored in the `initial.pwd` file, located at the root of Tolgee's data path.\n\n" +
        ":::tip\n" +
        "Once set, you don't need to set this property anymore, " +
        "and it is recommended you unset it so the password is " +
        "not stored in plaintext in config files.\n\n" +
        "If you set this field to something else, the initial user's password will be updated **unless the password " +
        "was updated once via the Tolgee web UI**.\n" +
        ":::\n\n",
  )
  var initialPassword: String? = null,
  @DocProperty(
    description =
      "Whether screenshots and uploaded images should be protected by Tolgee. " +
        "When enabled, they are served with an access token valid for\n" +
        "a set period of time to prevent unauthorized access to images. " +
        "When disabled, they can be opened without authentication " +
        "by anyone who knows or guesses their URL.",
    defaultExplanation = "`true` when authentication is enabled, `false` otherwise.",
  )
  var securedImageRetrieval: Boolean? = null,
  @DocProperty(
    description =
      "When enabled, creates Demo project and quick start guide for inital user\n",
  )
  var createDemoForInitialUser: Boolean = true,
  @DocProperty(
    description = "Expiration time of a generated image access token in milliseconds.",
    defaultExplanation = "= 2 hours",
  )
  var securedImageTimestampMaxAge: Long = 2 * 60 * 60 * 1000,
  @E2eRuntimeMutable
  @DocProperty(
    description =
      "Whether regular users are allowed to create organizations. " +
        "When `false`, only administrators can create organizations.\n" +
        "By default, when the user has no organization, one is created for them; " +
        "this doesn't apply when this setting is set to `false`. " +
        "In that case, the user without organization has no permissions on the server.\n\n" +
        "When SSO authentication is enabled, users created by SSO don't have their " +
        "own organization automatically created no matter the value of this setting.",
  )
  var userCanCreateOrganizations: Boolean = true,
  @DocProperty(
    description =
      "When enabled, registrations from disposable / throw-away email providers " +
        "(e.g. `mailinator.com`) are rejected. The blocklist is a bundled snapshot of the " +
        "community-maintained [disposable-email-domains]" +
        "(https://github.com/disposable-email-domains/disposable-email-domains) list.\n\n" +
        "Use `blockedEmailDomains` to block additional domains and `allowedEmailDomains` " +
        "to allow domains that the bundled list flags by mistake.",
  )
  var blockDisposableEmails: Boolean = true,
  @DocProperty(
    description =
      "When enabled, sign-ups whose email is a " +
        "[subaddressing](https://en.wikipedia.org/wiki/Email_address#Subaddressing) " +
        "alias of an existing account are rejected. For example, when `foo@gmail.com` already exists, " +
        "`foo+anything@gmail.com` is treated as the same account. The comparison is also case-insensitive.\n\n" +
        ":::note\n" +
        "This only affects **new registrations** — existing accounts and login are unaffected.\n" +
        ":::",
  )
  var blockEmailAliases: Boolean = true,
  @DocProperty(
    description =
      "Email domains for which `blockEmailAliases` does not apply, so e.g. `foo+test@example.com` can register " +
        "even when `foo@example.com` already exists. Matched case-insensitively against the domain part of the email.",
  )
  var emailAliasesAllowedDomains: MutableList<String> = mutableListOf(),
  @DocProperty(
    description =
      "Additional email domains to block from registration, on top of the bundled disposable-domain list. " +
        "Matched case-insensitively against the domain part of the email.",
  )
  var blockedEmailDomains: MutableList<String> = mutableListOf(),
  @DocProperty(
    description =
      "Email domains that are always allowed to register, even if present in the bundled disposable-domain " +
        "list or in `blockedEmailDomains`. Takes precedence over both. Useful for rescuing a domain that the " +
        "bundled list flags by mistake.",
  )
  var allowedEmailDomains: MutableList<String> = mutableListOf(),
  @NestedConfigurationProperty
  var sessionAudit: SessionAuditProperties = SessionAuditProperties(),
  @NestedConfigurationProperty
  var github: GithubAuthenticationProperties = GithubAuthenticationProperties(),
  @NestedConfigurationProperty
  var google: GoogleAuthenticationProperties = GoogleAuthenticationProperties(),
  @NestedConfigurationProperty
  var oauth2: OAuth2AuthenticationProperties = OAuth2AuthenticationProperties(),
  @NestedConfigurationProperty
  var ssoGlobal: SsoGlobalProperties = SsoGlobalProperties(),
  @NestedConfigurationProperty
  var ssoOrganizations: SsoOrganizationsProperties = SsoOrganizationsProperties(),
  @NestedConfigurationProperty
  var adminAccess: AdminAccessProperties = AdminAccessProperties(),
) {
  fun shouldSecureImageRetrieval() = securedImageRetrieval ?: enabled
}
