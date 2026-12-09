package dev.wasmo.brevity.integration

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class StaticsTest {
  @Test
  fun `happy path`() = runTest {
    val tester = BrevityIntegrationTester()
    val stringMap = tester.world.guest.testingTypes.stringMapEmpty()
    assertThat(stringMap.get("a")).isNull()
    assertThat(stringMap.keys()).isEmpty()
  }
}
