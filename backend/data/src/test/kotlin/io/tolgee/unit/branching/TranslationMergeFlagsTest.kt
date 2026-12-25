package io.tolgee.unit.branching

import io.tolgee.constants.MtServiceType
import io.tolgee.model.Language
import io.tolgee.model.Project
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.branching.snapshot.TranslationSnapshot
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class TranslationMergeFlagsTest {
  @Test
  fun `flags stay on the target when the text does not move`() {
    val target =
      Translation("same").apply {
        outdated = true
        auto = true
        mtProvider = MtServiceType.GOOGLE
      }
    val source = Translation("same")
    target.merge(source, null, BranchKeyMergeResolutionType.SOURCE)
    target.outdated.assert.isTrue()
    target.auto.assert.isTrue()
    target.mtProvider.assert.isEqualTo(MtServiceType.GOOGLE)
  }

  @Test
  fun `flags follow the source when its text moves in`() {
    val target = Translation("old").apply { outdated = true }
    val source =
      Translation("new").apply {
        auto = true
        mtProvider = MtServiceType.DEEPL
      }
    target.merge(source, null, BranchKeyMergeResolutionType.SOURCE)
    target.text.assert.isEqualTo("new")
    target.outdated.assert.isFalse()
    target.auto.assert.isTrue()
    target.mtProvider.assert.isEqualTo(MtServiceType.DEEPL)
  }

  @Test
  fun `flags follow the source when only its state moves in`() {
    val target =
      Translation("same").apply {
        state = TranslationState.TRANSLATED
        outdated = true
        auto = true
      }
    val source = Translation("same").apply { state = TranslationState.REVIEWED }
    target.merge(source, TranslationSnapshot("de", "same"), BranchKeyMergeResolutionType.SOURCE)
    target.state.assert.isEqualTo(TranslationState.REVIEWED)
    target.outdated.assert.isFalse()
    target.auto.assert.isFalse()
  }

  @Test
  fun `disabling a translation clears its flags and text`() {
    val target =
      Translation("target").apply {
        state = TranslationState.TRANSLATED
        outdated = true
      }
    val source = Translation().apply { state = TranslationState.DISABLED }
    val snapshot = TranslationSnapshot("de", "", TranslationState.UNTRANSLATED)
    target.merge(source, snapshot, BranchKeyMergeResolutionType.SOURCE)
    target.state.assert.isEqualTo(TranslationState.DISABLED)
    target.isEmpty().assert.isTrue()
  }

  @Test
  fun `keeping the target keeps its text when the source disabled the translation`() {
    val target = Translation("Servus").apply { state = TranslationState.TRANSLATED }
    val source = Translation().apply { state = TranslationState.DISABLED }
    target.merge(source, TranslationSnapshot("de", "Hallo"), BranchKeyMergeResolutionType.TARGET)
    target.text.assert.isEqualTo("Servus")
    target.state.assert.isEqualTo(TranslationState.TRANSLATED)
  }

  @Test
  fun `taking the source takes its text when the target disabled the translation`() {
    val target = Translation().apply { state = TranslationState.DISABLED }
    val source = Translation("Servus").apply { state = TranslationState.TRANSLATED }
    target.merge(source, TranslationSnapshot("de", "Hallo"), BranchKeyMergeResolutionType.SOURCE)
    target.text.assert.isEqualTo("Servus")
    target.state.assert.isEqualTo(TranslationState.TRANSLATED)
  }

  @Test
  fun `a translation disabled only on the source becomes disabled`() {
    val target = Translation("Hallo").apply { state = TranslationState.TRANSLATED }
    val source = Translation().apply { state = TranslationState.DISABLED }
    target.merge(source, TranslationSnapshot("de", "Hallo"), BranchKeyMergeResolutionType.SOURCE)
    target.state.assert.isEqualTo(TranslationState.DISABLED)
    target.isEmpty().assert.isTrue()
  }

  @Test
  fun `a text cleared by the chosen side stays cleared`() {
    val keptTarget = Translation()
    keptTarget.merge(Translation("new"), TranslationSnapshot("de", "old"), BranchKeyMergeResolutionType.TARGET)
    keptTarget.text.assert.isNull()

    val overwrittenTarget = Translation("new")
    overwrittenTarget.merge(Translation(), TranslationSnapshot("de", "old"), BranchKeyMergeResolutionType.SOURCE)
    overwrittenTarget.text.assert.isNull()
  }

  @Test
  fun `a review stays with the text it was done on`() {
    val snapshot = TranslationSnapshot("de", "old", TranslationState.TRANSLATED)
    val reviewedOldText = Translation("old").apply { state = TranslationState.REVIEWED }
    val newText = Translation("new").apply { state = TranslationState.TRANSLATED }

    val hotfixedTarget = Translation("new").apply { state = TranslationState.TRANSLATED }
    hotfixedTarget.isConflicting(reviewedOldText, snapshot).assert.isFalse()
    hotfixedTarget.merge(reviewedOldText, snapshot, BranchKeyMergeResolutionType.SOURCE)
    hotfixedTarget.text.assert.isEqualTo("new")
    hotfixedTarget.state.assert.isEqualTo(TranslationState.TRANSLATED)

    val reviewedTarget = Translation("old").apply { state = TranslationState.REVIEWED }
    reviewedTarget.merge(newText, snapshot, BranchKeyMergeResolutionType.SOURCE)
    reviewedTarget.text.assert.isEqualTo("new")
    reviewedTarget.state.assert.isEqualTo(TranslationState.TRANSLATED)
  }

  @Test
  fun `the same new text reviewed on one side only is a conflict`() {
    val snapshot = TranslationSnapshot("de", "old", TranslationState.REVIEWED)
    val source = Translation("new").apply { state = TranslationState.TRANSLATED }

    val keptTarget = Translation("new").apply { state = TranslationState.REVIEWED }
    keptTarget.isConflicting(source, snapshot).assert.isTrue()
    keptTarget.merge(source, snapshot, BranchKeyMergeResolutionType.TARGET)
    keptTarget.state.assert.isEqualTo(TranslationState.REVIEWED)

    val overwrittenTarget = Translation("new").apply { state = TranslationState.REVIEWED }
    overwrittenTarget.merge(source, snapshot, BranchKeyMergeResolutionType.SOURCE)
    overwrittenTarget.state.assert.isEqualTo(TranslationState.TRANSLATED)
  }

  private val english = Language().apply { tag = "en" }
  private val german = Language().apply { tag = "de" }
  private val french = Language().apply { tag = "fr" }
  private val project = Project().apply { baseLanguage = english }

  @Test
  fun `base text moving in marks non-moving non-empty siblings outdated`() {
    val target = key(en = "old", de = "Hallo", fr = "")
    val source = key(en = "new", de = "Hallo", fr = "")
    source.translation(german).outdated = true
    target.merge(source, null, BranchKeyMergeResolutionType.SOURCE)
    target
      .translation(english)
      .outdated.assert
      .isFalse()
    target
      .translation(german)
      .outdated.assert
      .isTrue()
    target
      .translation(french)
      .outdated.assert
      .isFalse()
  }

  @Test
  fun `sibling checked again on the source does not become outdated`() {
    val target = key(en = "old", de = "Hallo", fr = "")
    target.merge(key(en = "new", de = "Hallo", fr = ""), null, BranchKeyMergeResolutionType.SOURCE)
    target
      .translation(german)
      .outdated.assert
      .isFalse()
  }

  @Test
  fun `sibling with its own text on the target becomes outdated`() {
    val target = key(en = "old", de = "Servus", fr = "")
    val source = key(en = "new", de = "Hallo", fr = "")
    val snapshot = KeySnapshot("key", originalKeyId = 1, branchKeyId = 2)
    snapshot.translations = mutableListOf(TranslationSnapshot("en", "old"), TranslationSnapshot("de", "Hallo"))
    target.merge(source, snapshot, BranchKeyMergeResolutionType.SOURCE)
    target
      .translation(german)
      .outdated.assert
      .isTrue()
  }

  @Test
  fun `sibling written for another base text arrives outdated`() {
    val target = key(en = "B", de = "Hallo", fr = "")
    val source = key(en = "C", de = "Hallo2", fr = "")
    val snapshot = KeySnapshot("key", originalKeyId = 1, branchKeyId = 2)
    snapshot.translations = mutableListOf(TranslationSnapshot("en", "A"), TranslationSnapshot("de", "Hallo"))
    target.merge(source, snapshot, BranchKeyMergeResolutionType.TARGET)
    target
      .translation(english)
      .text.assert
      .isEqualTo("B")
    target
      .translation(german)
      .text.assert
      .isEqualTo("Hallo2")
    target
      .translation(german)
      .outdated.assert
      .isTrue()
  }

  @Test
  fun `an empty base row moving in does not mark siblings outdated`() {
    val target = key(en = "", de = "Servus", fr = "")
    target.translations.removeIf { it.language.tag == "en" }
    val snapshot = KeySnapshot("key", originalKeyId = 1, branchKeyId = 2)
    snapshot.translations = mutableListOf(TranslationSnapshot("de", "Hallo"))
    target.merge(key(en = "", de = "Hallo", fr = ""), snapshot, BranchKeyMergeResolutionType.SOURCE)
    target
      .translation(german)
      .outdated.assert
      .isFalse()
  }

  @Test
  fun `sibling keeps its flag when the base text does not move`() {
    val target = key(en = "same", de = "Hallo", fr = "")
    target.merge(key(en = "same", de = "Hallo", fr = "Bonjour"), null, BranchKeyMergeResolutionType.SOURCE)
    target
      .translation(french)
      .text.assert
      .isEqualTo("Bonjour")
    target
      .translation(german)
      .outdated.assert
      .isFalse()
  }

  @Test
  fun `sibling keeps its flag when the target base text wins`() {
    val target = key(en = "target", de = "Hallo", fr = "")
    target.merge(key(en = "source", de = "Hallo", fr = ""), null, BranchKeyMergeResolutionType.TARGET)
    target
      .translation(english)
      .text.assert
      .isEqualTo("target")
    target
      .translation(german)
      .outdated.assert
      .isFalse()
  }

  private fun key(
    en: String,
    de: String,
    fr: String,
  ): Key {
    val key = Key("key", project)
    key.translations =
      mutableListOf(Translation(en, key, english), Translation(de, key, german), Translation(fr, key, french))
    return key
  }

  private fun Key.translation(language: Language) = translations.single { it.language.tag == language.tag }
}
