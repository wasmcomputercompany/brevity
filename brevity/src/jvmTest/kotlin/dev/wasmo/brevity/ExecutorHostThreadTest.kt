package dev.wasmo.brevity

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

class ExecutorHostThreadTest {
  @Test
  fun `check succeeds on the host thread`() = runTest {
    val hostThread = ExecutorHostThread(
      name = "ExecutorHostThreadTest (succeeds)",
      keepAliveDuration = 10.milliseconds,
    )

    withContext(hostThread.dispatcher) {
      hostThread.check()
    }
  }

  @Test
  fun `check throws on the wrong thread`() = runTest {
    val hostThread = ExecutorHostThread(
      name = "ExecutorHostThreadTest (throws)",
      keepAliveDuration = 10.milliseconds,
    )

    // The test thread is the wrong thread.
    assertFailsWith<IllegalStateException> {
      hostThread.check()
    }

    // Another HostThread is also the wrong thread.
    val anotherHostThread = ExecutorHostThread(
      name = "ExecutorHostThreadTest (wrong one)",
      keepAliveDuration = 10.milliseconds,
    )
    withContext(anotherHostThread.dispatcher) {
      assertFailsWith<IllegalStateException> {
        hostThread.check()
      }
    }
  }
}
