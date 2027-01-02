package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.LanguagesFacade
import io.tolgee.api.v2.controllers.batch.BatchJobManagementController
import io.tolgee.api.v2.controllers.batch.BatchJobsFacade
import io.tolgee.api.v2.controllers.batch.StartBatchJobController
import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.batch.request.MachineTranslationRequest
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.util.executeInNewTransaction
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager

@Component
class BatchJobMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val batchJobsFacade: BatchJobsFacade,
  private val keyFacade: KeyFacade,
  private val languagesFacade: LanguagesFacade,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val getBatchJobSpec = buildSpec(BatchJobManagementController::get, "get_batch_job_status")
  private val machineTranslateSpec = buildSpec(StartBatchJobController::machineTranslation, "machine_translate")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "get_batch_job_status",
      "Get batch job status",
      McpToolEffect.READ_ONLY,
      "Get the status of a batch job (e.g. machine translation) by its ID. Use to poll for completion.",
      toolSchema {
        projectId()
        number("jobId", "ID of the batch job", required = true)
      },
      spec = getBatchJobSpec,
    ) { request ->
      mcpRequestContext.executeAs(getBatchJobSpec, request.arguments.getProjectId()) {
        val jobId = request.arguments.requireLong("jobId")
        executeInNewTransaction(transactionManager) {
          val view = batchJobsFacade.getView(jobId)
          BatchJobProgress(
            jobId = view.batchJob.id,
            status = view.batchJob.status,
            type = view.batchJob.type,
            progress = view.progress,
            totalItems = view.batchJob.totalItems,
            errorMessage = view.errorMessage?.code,
          )
        }
      }
    }

    registrar.addTool(
      "machine_translate",
      "Machine translate keys",
      McpToolEffect.WRITE,
      "Start machine translation for specified keys into target languages; it overwrites the current " +
        "translations in those languages, the previous texts stay in the translation history. " +
        "Reviewed translations are skipped when the project protects them and you cannot change translation states. " +
        "Returns a jobId: use get_batch_job_status to poll for completion.",
      toolSchema {
        projectId()
        stringArray("keyNames", "Names of keys to translate", required = true)
        stringArray("targetLanguageTags", "Language tags to translate into (e.g. ['de', 'fr'])", required = true)
        string("namespace", "Optional: namespace of the keys")
        string("branch", "Optional: branch name")
      },
      openWorld = true,
      spec = machineTranslateSpec,
    ) { request ->
      mcpRequestContext.executeAs(machineTranslateSpec, request.arguments.getProjectId()) {
        val keyNames = request.arguments.requireStringList("keyNames")
        val targetLanguageTags = request.arguments.requireStringList("targetLanguageTags")
        val namespace = request.arguments.getString("namespace")
        val branch = request.arguments.getString("branch")

        executeInNewTransaction(transactionManager) {
          val data = MachineTranslationRequest()
          data.keyIds = keyFacade.getByNames(keyNames, namespace, branch).map { it.id }
          data.targetLanguageIds = languagesFacade.getByTags(targetLanguageTags).map { it.id }

          val batchJob = batchJobsFacade.startMachineTranslation(data)

          StartedBatchJob(batchJob.id, batchJob.status, batchJob.type, batchJob.totalItems)
        }
      }
    }
  }
}
