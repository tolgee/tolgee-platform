package io.tolgee

import com.example.ExternalConfigProperties
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.ApplicationContext
import org.springframework.test.context.TestContext

class ConfigurationPropertiesResetListenerUnitTest {
  private val listener = ConfigurationPropertiesResetListener()

  private class Unserializable {
    @Suppress("unused")
    val boom: String get() = throw IllegalArgumentException("getter blows up")
  }

  @ConfigurationProperties(prefix = "test.own")
  private class OwnRoot

  private data class Holder(
    val value: String,
  )

  @ConfigurationProperties(prefix = "test.mutable")
  class MutableRoot {
    var value: String = "baseline"
  }

  @Test
  fun `a mutation made after the class started, as in @BeforeAll, is undone when the class finishes`() {
    val root = MutableRoot()
    val testContext = testContextHolding(root)

    listener.beforeTestClass(testContext)
    root.value = "set in @BeforeAll"
    listener.beforeTestMethod(testContext)
    root.value = "set in the test"
    listener.afterTestMethod(testContext)
    assertThat(root.value).isEqualTo("set in @BeforeAll")
    listener.afterTestClass(testContext)

    assertThat(root.value).isEqualTo("baseline")
  }

  @Test
  fun `a snapshot is not restored into a context other than the one it was taken from`() {
    val root = MutableRoot()
    val testContext = testContextHolding(root)

    listener.beforeTestMethod(testContext)
    root.value = "set in the test"
    val newContext = Mockito.mock(ApplicationContext::class.java)
    Mockito.`when`(testContext.applicationContext).thenReturn(newContext)
    listener.afterTestMethod(testContext)

    assertThat(root.value).isEqualTo("set in the test")
  }

  private fun testContextHolding(root: Any): TestContext {
    val applicationContext = Mockito.mock(ApplicationContext::class.java)
    Mockito
      .`when`(applicationContext.getBeansWithAnnotation(ConfigurationProperties::class.java))
      .thenReturn(mapOf("root" to root))
    val attributes = mutableMapOf<String, Any?>()
    val testContext = Mockito.mock(TestContext::class.java)
    Mockito.`when`(testContext.applicationContext).thenReturn(applicationContext)
    Mockito.`when`(testContext.hasApplicationContext()).thenReturn(true)
    Mockito
      .doAnswer { attributes[it.getArgument(0)] = it.getArgument(1) }
      .`when`(testContext)
      .setAttribute(Mockito.anyString(), Mockito.any())
    Mockito.`when`(testContext.getAttribute(Mockito.anyString())).thenAnswer { attributes[it.getArgument(0)] }
    return testContext
  }

  @Test
  fun `wraps a snapshot failure with the offending bean name and class, chaining the cause`() {
    assertThatThrownBy {
      listener.snapshotBean("badBean", Unserializable())
    }.isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("badBean")
      .hasMessageContaining(Unserializable::class.java.name)
      .hasCauseInstanceOf(Exception::class.java)
  }

  @Test
  fun `returns the json for a serializable bean`() {
    assertThat(listener.snapshotBean("ok", Holder("v"))).contains("\"value\":\"v\"")
  }

  @Test
  fun `wraps a restore failure with the offending bean name, and fails loud on an unknown property`() {
    assertThatThrownBy {
      listener.restoreBean("badBean", Holder("v"), """{"value":"v","ghost":1}""")
    }.isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("badBean")
      .hasMessageContaining(Holder::class.java.name)
      .hasCauseInstanceOf(Exception::class.java)
  }

  @Test
  fun `selects only io_tolgee beans annotated on their own class`() {
    assertThat(listener.isResettableRoot(OwnRoot())).isTrue()
    assertThat(listener.isResettableRoot(ExternalConfigProperties())).isFalse()
    assertThat(listener.isResettableRoot(Holder("v"))).isFalse()
  }

  @Test
  fun `does not load a new context after DirtiesContext closed the test's one`() {
    val testContext = Mockito.mock(TestContext::class.java)
    Mockito.`when`(testContext.hasApplicationContext()).thenReturn(false)
    Mockito.`when`(testContext.getAttribute(Mockito.anyString())).thenReturn(mapOf("root" to "{}"))

    listener.afterTestMethod(testContext)

    Mockito.verify(testContext, Mockito.never()).applicationContext
  }

  @Test
  fun `a Mockito spy of a root is selected for reset`() {
    assertThat(listener.isResettableRoot(Mockito.spy(OwnRoot::class.java))).isTrue()
  }
}
