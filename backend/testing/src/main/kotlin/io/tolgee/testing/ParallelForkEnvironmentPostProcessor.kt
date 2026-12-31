package io.tolgee.testing

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

/**
 * Gives every parallel Gradle test JVM its own Postgres container and data directory.
 * The first one keeps the configured values.
 */
class ParallelForkEnvironmentPostProcessor : EnvironmentPostProcessor {
  override fun postProcessEnvironment(
    environment: ConfigurableEnvironment,
    application: SpringApplication,
  ) {
    val fork = forkIndex(System.getProperty("org.gradle.test.worker"), System.getProperty("tolgee.test.forks"))
    if (fork == 0) {
      return
    }
    val port = environment.getProperty(PORT, Int::class.java) ?: return
    environment.propertySources.addFirst(
      MapPropertySource(
        "parallelTestFork",
        mapOf(
          PORT to port + fork * PORT_STEP,
          CONTAINER to "${environment.getProperty(CONTAINER)}_$fork",
          DATA_PATH to "${environment.getProperty(DATA_PATH)}_$fork",
        ),
      ),
    )
  }

  companion object {
    private const val PORT = "tolgee.postgres-autostart.port"
    private const val CONTAINER = "tolgee.postgres-autostart.container-name"
    private const val DATA_PATH = "tolgee.data-path"
    private const val PORT_STEP = 100

    /** Gradle numbers the test JVMs of a build one after another, so those that run together differ in the remainder. */
    fun forkIndex(
      worker: String?,
      forks: String?,
    ): Int {
      val total = forks?.toInt() ?: return 0
      return (worker?.toInt() ?: return 0) % total
    }
  }
}
