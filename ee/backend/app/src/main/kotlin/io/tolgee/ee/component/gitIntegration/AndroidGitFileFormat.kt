package io.tolgee.ee.component.gitIntegration

/** Android and Compose resources: the children of `<resources>`. */
object AndroidGitFileFormat : WholeFileGitFormat() {
  override fun read(text: String): GitFileEntriesInterface? = XmlEntries.read(text, root = "resources", keyed = false)

  /** An id is the kind, the name, and a product other than the default: `text:name@tablet`. */
  override fun nameOf(id: String): String = id.substringAfter(':').substringBefore('@')
}
