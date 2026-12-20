package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.ProjectBuilder
import io.tolgee.model.Language
import io.tolgee.model.branching.Branch
import io.tolgee.model.key.Key
import io.tolgee.model.key.Namespace

class BranchMergeBaselineTestData(
  shopIsDefaultNamespace: Boolean = false,
) : BranchMergeTestData() {
  lateinit var germanLanguage: Language
  lateinit var shopNamespace: Namespace
  lateinit var mainGermanKey: Key
  lateinit var featureGermanKey: Key
  lateinit var mainShopKeyA: Key
  lateinit var featureShopKeyA: Key
  lateinit var mainShopKeyB: Key
  lateinit var featureShopKeyB: Key

  companion object {
    const val GERMAN_KEY_NAME = "german-key"
    const val SHOP_NAMESPACE_NAME = "shop"
  }

  init {
    projectBuilder.apply {
      germanLanguage = addGerman().self
      shopNamespace = addNamespace { name = SHOP_NAMESPACE_NAME }.self
      mainGermanKey = addPlainKey(GERMAN_KEY_NAME, mainBranch, german = "Basis")
      featureGermanKey = addPlainKey(GERMAN_KEY_NAME, featureBranch, german = "Basis")
      mainShopKeyA = addPlainKey("a", mainBranch, shopNamespace)
      featureShopKeyA = addPlainKey("a", featureBranch, shopNamespace)
      mainShopKeyB = addPlainKey("b", mainBranch, shopNamespace)
      featureShopKeyB = addPlainKey("b", featureBranch, shopNamespace)
      if (shopIsDefaultNamespace) self.defaultNamespace = shopNamespace
    }
  }

  private fun ProjectBuilder.addPlainKey(
    name: String,
    branch: Branch,
    namespace: Namespace? = null,
    german: String? = null,
  ): Key =
    addKey {
      this.name = name
      this.branch = branch
      this.namespace = namespace
    }.build {
      addTranslation("en", "Base")
      german?.let { addTranslation("de", it) }
    }.self
}
