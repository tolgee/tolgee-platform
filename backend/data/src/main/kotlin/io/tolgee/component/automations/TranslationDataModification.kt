package io.tolgee.component.automations

import io.tolgee.model.Language
import io.tolgee.model.Project
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation

private val TRANSLATION_DATA_ENTITIES = setOf(Translation::class, Key::class, Language::class, Project::class)

fun ActivityRevision.isTranslationDataModification(): Boolean {
  return modifiedEntities.any { modifiedEntity ->
    TRANSLATION_DATA_ENTITIES.any { it.simpleName == modifiedEntity.entityClass }
  }
}
