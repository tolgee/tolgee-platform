package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.ImageUploadFacade
import io.tolgee.api.v2.controllers.KeyScreenshotController
import io.tolgee.api.v2.controllers.KeyScreenshotFacade
import io.tolgee.api.v2.controllers.V2ImageUploadController
import io.tolgee.constants.Message
import io.tolgee.dtos.request.key.KeyScreenshotsByNameDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.Screenshot
import org.springframework.core.io.ByteArrayResource
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.util.Base64

@Component
class ScreenshotMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val imageUploadFacade: ImageUploadFacade,
  private val keyScreenshotFacade: KeyScreenshotFacade,
  private val objectMapper: ObjectMapper,
) : McpToolsProvider {
  companion object {
    private const val MAX_BASE64_LENGTH = 15_000_000
    private const val MAX_LISTED_KEYS = 20
    private const val URLS_DESCRIPTION =
      "Each screenshot has a url of the full image and a thumbnailUrl of a small preview, both fetchable " +
        "with a plain GET without credentials; when the server secures image access the URLs are signed " +
        "and stop working after a while, so call again for fresh ones."
  }

  private val uploadImageSpec =
    buildSpec(V2ImageUploadController::upload, "upload_image").copy(isGlobalRoute = true)

  private val getImageUploadUrlSpec =
    buildSpec(V2ImageUploadController::upload, "get_image_upload_url").copy(isGlobalRoute = true)

  private val addKeyScreenshotsSpec =
    buildSpec(KeyScreenshotController::uploadScreenshot, "add_key_screenshots")

  private val getKeyScreenshotsSpec =
    buildSpec(KeyScreenshotController::getKeyScreenshots, "get_key_screenshots")

  private val removeKeyScreenshotsSpec =
    buildSpec(KeyScreenshotController::deleteScreenshots, "remove_key_screenshots")

  private val listScreenshotsSpec =
    buildSpec(KeyScreenshotController::getKeyScreenshots, "list_screenshots")

  private val deleteScreenshotsSpec =
    buildSpec(KeyScreenshotController::deleteScreenshots, "delete_screenshots")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "get_image_upload_url",
      "Get image upload URL",
      McpToolEffect.WRITE,
      "(Recommended) Get a short-lived URL for uploading a screenshot image out-of-band, instead of " +
        "sending the image bytes through the model with upload_image. " +
        "Returns { uploadUrl, expiresInSeconds }; the server may limit how many images one user uploads this way. " +
        "Upload the image file to that URL as multipart field 'image' " +
        "(e.g. `curl -F image=@<file> \"<uploadUrl>\"`); the response contains an " +
        "'uploadedImageId' to reference in the screenshots field of create_keys or add_key_screenshots.",
      toolSchema { },
      spec = getImageUploadUrlSpec,
      output =
        outputSchema {
          string("uploadUrl", "URL to upload the image file to, as multipart field 'image'")
          number("expiresInSeconds", "How long the URL stays valid")
        },
    ) { _ ->
      mcpRequestContext.executeAs(getImageUploadUrlSpec) {
        val issued = imageUploadFacade.issueUploadUrl()
        textResult(
          objectMapper.writeValueAsString(
            mapOf(
              "uploadUrl" to issued.uploadUrl,
              "expiresInSeconds" to issued.expiresInSeconds,
            ),
          ),
        )
      }
    }

    registrar.addTool(
      "upload_image",
      "Upload image",
      McpToolEffect.WRITE,
      "(Not recommended: prefer get_image_upload_url, which avoids sending image bytes through the " +
        "model.) Upload a screenshot image for later use with create_keys or add_key_screenshots. " +
        "Returns an uploadedImageId that can be referenced in the screenshots field.",
      toolSchema {
        string("image", "Base64-encoded PNG or JPEG image data", required = true)
      },
      spec = uploadImageSpec,
      output =
        outputSchema {
          number("uploadedImageId", "ID to reference in the screenshots field of create_keys or add_key_screenshots")
        },
    ) { request ->
      mcpRequestContext.executeAs(uploadImageSpec) {
        val base64 = request.arguments.requireString("image")
        if (base64.length > MAX_BASE64_LENGTH) throw BadRequestException(Message.FILE_TOO_BIG)

        val imageBytes =
          try {
            Base64.getDecoder().decode(base64)
          } catch (e: IllegalArgumentException) {
            invalidArgument("image", "not valid base64")
          }

        val imageEntity = imageUploadFacade.store(ByteArrayResource(imageBytes))
        textResult(objectMapper.writeValueAsString(mapOf("uploadedImageId" to imageEntity.id)))
      }
    }

    registrar.addTool(
      "add_key_screenshots",
      "Add key screenshots",
      McpToolEffect.WRITE,
      "Add screenshots to existing translation keys. " +
        "First obtain an uploadedImageId via get_image_upload_url (recommended) or upload_image (legacy " +
        "base64), then use this tool to associate the image(s) with keys. " +
        "Use this when you need to add screenshots to keys that already exist. " +
        "Give each screenshot a description of what it shows, so it can be told apart later.",
      toolSchema {
        projectId()
        objectArray("keyScreenshots", "List of keys and their screenshots", required = true) {
          string("keyName", "Translation key name", required = true)
          string("namespace", "Optional: namespace of the key")
          screenshotsField("Screenshots to associate with this key", required = true)
        }
        string("branch", "Optional: branch name")
      },
      spec = addKeyScreenshotsSpec,
      output =
        outputSchema {
          boolean("success", "Always true")
          number("keyCount", "Number of entries in keyScreenshots")
        },
    ) { request ->
      mcpRequestContext.executeAs(addKeyScreenshotsSpec, request.arguments.getProjectId()) {
        val items =
          request.arguments.requireList("keyScreenshots").map { entry ->
            KeyScreenshotsByNameDto(
              keyName = entry.requireString("keyName"),
              namespace = entry.getString("namespace"),
              screenshots = parseScreenshotDtos(entry.requireList("screenshots")),
            )
          }
        keyScreenshotFacade.addUploadedImages(items, request.arguments.getString("branch"))
        textResult(objectMapper.writeValueAsString(mapOf("success" to true, "keyCount" to items.size)))
      }
    }

    registrar.addTool(
      "get_key_screenshots",
      "Get key screenshots",
      McpToolEffect.READ_ONLY,
      "List the screenshots attached to a translation key, with the description given when each was attached " +
        "(null for screenshots attached without one) and the positions of the key in each one. " +
        "$URLS_DESCRIPTION " +
        "Use the returned screenshotId with remove_key_screenshots. " +
        "Use list_screenshots to find screenshots across the whole project.",
      toolSchema {
        projectId()
        string("keyName", "Translation key name", required = true)
        string("namespace", "Optional: namespace of the key")
        string("branch", "Optional: branch name")
      },
      spec = getKeyScreenshotsSpec,
      output =
        outputSchema {
          objectArray("screenshots", "The screenshots attached to the key") {
            screenshotFields()
            objectArray("positions", "Positions of the key's text in the screenshot", nullable = true) {
              number("x", "X coordinate in pixels")
              number("y", "Y coordinate in pixels")
              number("width", "Width in pixels")
              number("height", "Height in pixels")
            }
          }
        },
    ) { request ->
      mcpRequestContext.executeAs(getKeyScreenshotsSpec, request.arguments.getProjectId()) {
        val references =
          keyScreenshotFacade.getReferences(
            request.arguments.requireString("keyName"),
            request.arguments.getString("namespace"),
            request.arguments.getString("branch"),
          )
        val result =
          references.map { screenshotMap(it.screenshot) + ("positions" to it.positions) }
        textResult(objectMapper.writeValueAsString(mapOf("screenshots" to result)))
      }
    }

    registrar.addTool(
      "remove_key_screenshots",
      "Remove key screenshots",
      McpToolEffect.DESTRUCTIVE,
      "Remove screenshots from a translation key, e.g. after a redesign. " +
        "Get the screenshot IDs from get_key_screenshots and pick the ones to remove by their description. " +
        "A screenshot no key uses any more is deleted.",
      toolSchema {
        projectId()
        string("keyName", "Translation key name", required = true)
        numberArray("screenshotIds", "IDs of the screenshots to remove from the key", required = true)
        string("namespace", "Optional: namespace of the key")
        string("branch", "Optional: branch name")
      },
      spec = removeKeyScreenshotsSpec,
      output =
        outputSchema {
          boolean("removed", "Always true")
          number("screenshotCount", "Number of screenshot IDs given")
        },
    ) { request ->
      mcpRequestContext.executeAs(removeKeyScreenshotsSpec, request.arguments.getProjectId()) {
        val ids = request.arguments.getLongList("screenshotIds") ?: emptyList()
        keyScreenshotFacade.remove(
          request.arguments.requireString("keyName"),
          request.arguments.getString("namespace"),
          request.arguments.getString("branch"),
          ids,
        )
        textResult(objectMapper.writeValueAsString(mapOf("removed" to true, "screenshotCount" to ids.size)))
      }
    }

    registrar.addTool(
      "list_screenshots",
      "List screenshots",
      McpToolEffect.READ_ONLY,
      "List the screenshots of a Tolgee project with their descriptions and the keys they are attached to. " +
        "Returns up to 100 screenshots per page; each lists its first $MAX_LISTED_KEYS keys and the full keyCount. " +
        "When keyCount is higher, get all the keys with list_keys and its filterScreenshotId before you replace " +
        "the screenshot, or the keys not listed lose it. $URLS_DESCRIPTION " +
        "To replace an outdated screen: find it here by its description, remove it with delete_screenshots, " +
        "upload the new image (get_image_upload_url) and attach it with add_key_screenshots.",
      toolSchema {
        projectId()
        string("search", "Optional: only screenshots whose description contains this text (case-insensitive)")
        string(
          "filterKeyName",
          "Optional: only screenshots attached to this key. Exact key name, case-sensitive, no wildcards; " +
            "fails with key_not_found when there is no such key.",
        )
        string("filterKeyNamespace", "Optional: namespace of the key given in filterKeyName")
        string("branch", "Optional: branch name")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listScreenshotsSpec,
      output =
        pagedOutputSchema("The screenshots of this page") {
          screenshotFields()
          number("keyCount", "Number of keys the screenshot is attached to")
          objectArray("keys", "The first $MAX_LISTED_KEYS keys the screenshot is attached to") { keyNameAndNamespace() }
        },
    ) { request ->
      mcpRequestContext.executeAs(listScreenshotsSpec, request.arguments.getProjectId()) {
        val page =
          keyScreenshotFacade.list(
            branch = request.arguments.getString("branch"),
            keyName = request.arguments.getString("filterKeyName"),
            namespace = request.arguments.getString("filterKeyNamespace"),
            search = request.arguments.getString("search"),
            pageable = PageRequest.of(request.arguments.getInt("page") ?: 0, 100, Sort.by("id")),
          )
        val result =
          pagedResponse(page) { (screenshot, keys) ->
            screenshotMap(screenshot) +
              mapOf(
                "keyCount" to keys.size,
                "keys" to
                  keys.take(MAX_LISTED_KEYS).map { mapOf("keyName" to it.name, "namespace" to it.namespace?.name) },
              )
          }
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "delete_screenshots",
      "Delete screenshots",
      McpToolEffect.DESTRUCTIVE,
      "Delete screenshots by ID: each is removed from all its keys in the branch, e.g. after a redesign. " +
        "Get the IDs from list_screenshots. If any ID is not found, nothing is deleted. " +
        "Use remove_key_screenshots to detach a screenshot from one key only.",
      toolSchema {
        projectId()
        numberArray("screenshotIds", "IDs of the screenshots to delete", required = true)
        string("branch", "Optional: branch name")
      },
      spec = deleteScreenshotsSpec,
      output =
        outputSchema {
          boolean("deleted", "Always true")
          number("screenshotCount", "Number of screenshots deleted")
          number("keyCount", "Number of keys the screenshots were removed from")
        },
    ) { request ->
      mcpRequestContext.executeAs(deleteScreenshotsSpec, request.arguments.getProjectId()) {
        val ids =
          request.arguments
            .getLongList("screenshotIds")
            .orEmpty()
            .toSet()
        val keyCount = keyScreenshotFacade.delete(ids, request.arguments.getString("branch"))
        textResult(
          objectMapper.writeValueAsString(
            mapOf("deleted" to true, "screenshotCount" to ids.size, "keyCount" to keyCount),
          ),
        )
      }
    }
  }

  private fun screenshotMap(screenshot: Screenshot): Map<String, Any?> =
    mapOf(
      "screenshotId" to screenshot.id,
      "description" to screenshot.description,
      "width" to screenshot.width,
      "height" to screenshot.height,
      "url" to keyScreenshotFacade.getFileUrl(screenshot.filename),
      "thumbnailUrl" to keyScreenshotFacade.getFileUrl(screenshot.thumbnailFilename),
    )
}
