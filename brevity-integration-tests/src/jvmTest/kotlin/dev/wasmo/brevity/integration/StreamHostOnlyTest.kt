package dev.wasmo.brevity.integration

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.receiveAll
import dev.wasmo.brevity.receiveOrNull
import dev.wasmo.brevity.send
import dev.wasmo.brevity.trySend
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

/**
 * Test stream APIs without bridging anything to the guest.
 *
 * This testing strategy is most appropriate for convenience functions that bottom out in our
 * bridged functions.
 */
class StreamHostOnlyTest {
  @Test
  fun `send all`() = runTest {
    val [sender, receiver] = Stream<String>()

    awaitAll(
      async {
        delayUntil(1.seconds)
        sender.send(listOf("a", "b", "c"))
        sender.close()
      },
      async {
        delayUntil(2.seconds)
        assertThat(receiver.receiveOrNull()).isEqualTo("a")
      },
      async {
        delayUntil(3.seconds)
        assertThat(receiver.receiveOrNull()).isEqualTo("b")
      },
      async {
        delayUntil(4.seconds)
        assertThat(receiver.receiveOrNull()).isEqualTo("c")
      },
      async {
        delayUntil(5.seconds)
        assertThat(receiver.receiveOrNull()).isNull()
      },
    )
  }

  @Test
  fun `receive all`() = runTest {
    val [sender, receiver] = Stream<String>()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.receiveAll()).containsExactly("a", "b", "c")
        receiver.close()
      },
      async {
        delayUntil(2.seconds)
        assertThat(sender.trySend("a")).isEqualTo(true)
      },
      async {
        delayUntil(3.seconds)
        assertThat(sender.trySend("b")).isEqualTo(true)
      },
      async {
        delayUntil(4.seconds)
        assertThat(sender.trySend("c")).isEqualTo(true)
      },
      async {
        delayUntil(5.seconds)
        sender.close()
      },
    )
  }
}
