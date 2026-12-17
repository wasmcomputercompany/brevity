package dev.wasmo.brevity.integration

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

/**
 * Confirm we dynamically detect calls from the wrong host thread.
 */
class HostBridgeTest {
  @Test
  fun `call sync function from wrong thread`() = runTest {
    val tester = BrevityIntegrationTester()

    withContext(Dispatchers.IO) {
      assertFailsWith<IllegalStateException> {
        tester.world.guest.sum(5L, 10L)
      }
    }
  }

  @Test
  fun `call async function from wrong thread`() = runTest {
    val tester = BrevityIntegrationTester()

    withContext(Dispatchers.IO) {
      assertFailsWith<IllegalStateException> {
        tester.world.guest.parallelSleep(1U, 1UL)
      }
    }
  }
}
