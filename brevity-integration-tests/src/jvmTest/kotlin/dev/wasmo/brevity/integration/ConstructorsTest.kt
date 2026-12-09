package dev.wasmo.brevity.integration

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class ConstructorsTest {
  @Test
  fun `happy path`() = runTest {
    val tester = BrevityIntegrationTester()
    val entries = listOf(
      "a" to "apple",
      "b" to "banana",
      "c" to "coffee",
    )
    val stringMap = tester.world.guest.testingTypes.stringMap(entries)
    assertThat(stringMap.get("a")).isEqualTo("apple")
    assertThat(stringMap.get("b")).isEqualTo("banana")
    assertThat(stringMap.get("c")).isEqualTo("coffee")
    assertThat(stringMap.get("d")).isNull()
    assertThat(stringMap.keys()).containsExactly("a", "b", "c")
  }
}
