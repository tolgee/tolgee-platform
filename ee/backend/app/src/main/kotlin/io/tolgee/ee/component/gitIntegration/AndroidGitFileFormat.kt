package io.tolgee.ee.component.gitIntegration

/** Android and Compose resources: the children of `<resources>`. */
object AndroidGitFileFormat : WholeFileGitFormat() {
  override fun read(text: String): GitFileEntriesInterface? = XmlEntries.read(text, root = "resources", keyed = false)
}
