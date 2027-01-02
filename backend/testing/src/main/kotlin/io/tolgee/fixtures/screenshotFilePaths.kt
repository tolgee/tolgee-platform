package io.tolgee.fixtures

import io.tolgee.model.Screenshot
import io.tolgee.service.key.ScreenshotService.Companion.SCREENSHOTS_STORAGE_FOLDER_NAME

val Screenshot.filePaths: List<String>
  get() = listOf(filename, middleSizedFilename!!, thumbnailFilename).map { "$SCREENSHOTS_STORAGE_FOLDER_NAME/$it" }
