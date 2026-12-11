package io.tolgee.hateoas.userPreferences

import org.springframework.hateoas.RepresentationModel

class UserPreferencesModel(
  var language: String?,
  var preferredOrganizationId: Long?,
  var timeZone: String?,
) : RepresentationModel<UserPreferencesModel>()
