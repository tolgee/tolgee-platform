package io.tolgee

import io.tolgee.testing.ConfigurationPropertiesSnapshot
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.ApplicationContext
import org.springframework.test.context.TestContext
import org.springframework.test.context.TestExecutionListener
import org.springframework.util.ClassUtils

class ConfigurationPropertiesResetListener : TestExecutionListener {
  override fun beforeTestClass(testContext: TestContext) {
    snapshotRoots(testContext, CLASS_SNAPSHOTS_ATTRIBUTE)
  }

  override fun beforeTestMethod(testContext: TestContext) {
    snapshotRoots(testContext, METHOD_SNAPSHOTS_ATTRIBUTE)
  }

  override fun afterTestMethod(testContext: TestContext) {
    restoreRoots(testContext, METHOD_SNAPSHOTS_ATTRIBUTE)
  }

  override fun afterTestClass(testContext: TestContext) {
    restoreRoots(testContext, CLASS_SNAPSHOTS_ATTRIBUTE)
  }

  private fun snapshotRoots(
    testContext: TestContext,
    attribute: String,
  ) {
    val byBeanName = rootBeans(testContext).mapValues { (name, bean) -> snapshotBean(name, bean) }
    testContext.setAttribute(attribute, Snapshots(testContext.applicationContext, byBeanName))
  }

  internal fun snapshotBean(
    name: String,
    bean: Any,
  ): String =
    try {
      ConfigurationPropertiesSnapshot.snapshot(bean)
    } catch (e: Exception) {
      throw IllegalStateException(
        "${javaClass.simpleName} could not snapshot @ConfigurationProperties bean '$name' " +
          "(${bean.javaClass.name}). A field on it is not Jackson-serializable — annotate it " +
          "@JsonIgnore or make it serializable.",
        e,
      )
    }

  private fun restoreRoots(
    testContext: TestContext,
    attribute: String,
  ) {
    if (!testContext.hasApplicationContext()) return
    val snapshots = testContext.getAttribute(attribute) as? Snapshots ?: return
    if (snapshots.context !== testContext.applicationContext) return
    val beans = rootBeans(testContext)
    snapshots.byBeanName.forEach { (name, snapshot) ->
      beans[name]?.let { restoreBean(name, it, snapshot) }
    }
  }

  internal fun restoreBean(
    name: String,
    bean: Any,
    snapshot: String,
  ) {
    try {
      ConfigurationPropertiesSnapshot.restore(bean, snapshot)
    } catch (e: Exception) {
      throw IllegalStateException(
        "${javaClass.simpleName} could not restore @ConfigurationProperties bean '$name' " +
          "(${bean.javaClass.name}). Its snapshot did not deserialize back into the live instance.",
        e,
      )
    }
  }

  private fun rootBeans(testContext: TestContext): Map<String, Any> =
    testContext.applicationContext
      .getBeansWithAnnotation(ConfigurationProperties::class.java)
      .filterValues { isResettableRoot(it) }

  internal fun isResettableRoot(bean: Any): Boolean {
    val userClass = ClassUtils.getUserClass(bean)
    return userClass.name.startsWith("io.tolgee.") &&
      userClass.isAnnotationPresent(ConfigurationProperties::class.java)
  }

  private class Snapshots(
    val context: ApplicationContext,
    val byBeanName: Map<String, String>,
  )

  companion object {
    private const val CLASS_SNAPSHOTS_ATTRIBUTE = "configurationPropertiesClassSnapshots"
    private const val METHOD_SNAPSHOTS_ATTRIBUTE = "configurationPropertiesMethodSnapshots"
  }
}
