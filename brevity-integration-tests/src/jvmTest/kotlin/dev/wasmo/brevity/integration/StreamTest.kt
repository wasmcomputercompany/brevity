package dev.wasmo.brevity.integration

import app.cash.burst.Burst
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.testing.TestHostThread
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import wit.wasmo.testing.StreamReceiver
import wit.wasmo.testing.StreamSender
import wit.wasmo.testing.Streams

/**
 * TODO: tests that call `assertFailsWith` assert that a specific function throws, but when built-in
 *   functions (like `stream-write-0`) throw, the entire Wasm engine should be immediately and
 *   permanently torn down. These tests make these failures look recoverable; they are not.
 */
@Burst
class StreamTest(
  private val orientation: Orientation,
) {
  @Test
  fun `happy path`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.receive(3)).containsExactly("a", "b", "c")
      },
      async {
        delayUntil(2.seconds)
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(3)
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `send is larger`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.receive(3)).containsExactly("a", "b", "c")
      },
      async {
        delayUntil(2.seconds)
        assertThat(sender.sendSome(listOf("a", "b", "c", "d", "e"))).isEqualTo(3)
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `receive is larger`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(2.seconds)
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(3)
      },
      async {
        delayUntil(1.seconds)
        assertThat(receiver.receive(5)).containsExactly("a", "b", "c")
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `sending to closed receiver immediately returns 0`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()
    assertThat(sender.isReceiverClosed()).isFalse()

    receiver.closeReceiver()
    assertThat(sender.sendSome(listOf("g", "h", "i"))).isEqualTo(0)
    assertThat(sender.isReceiverClosed()).isTrue()

    sender.closeSender()
  }

  @Test
  fun `receiving from closed sender immediately returns empty list`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()
    assertThat(receiver.isSenderClosed()).isFalse()

    sender.closeSender()
    assertThat(receiver.receive(1)).isEmpty()
    assertThat(receiver.isSenderClosed()).isTrue()

    receiver.closeReceiver()
  }

  @Test
  fun `send on a closed sender traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()
    sender.closeSender()
    assertFailsWith<IllegalStateException> {
      sender.sendSome(listOf("a", "b", "c"))
    }

    receiver.closeReceiver()
  }

  @Test
  fun `receiving on a closed receiver traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()
    receiver.closeReceiver()
    assertFailsWith<IllegalStateException> {
      receiver.receive(5)
    }

    sender.closeSender()
  }

  @Test
  fun `receiving while receiving traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [_, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          receiver.receive(1)
        }
      },
      async {
        delayUntil(2.seconds)
        assertFailsWith<ConcurrentModificationException> {
          receiver.receive(1)
        }
      },
      async {
        delayUntil(3.seconds)
        receiver.cancelReceive() // Unblock the first receive.
      },
    )
  }

  @Test
  fun `sending while sending traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, _] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          sender.sendSome(listOf("a"))
        }
      },
      async {
        delayUntil(2.seconds)
        assertFailsWith<ConcurrentModificationException> {
          sender.sendSome(listOf("b"))
        }
      },
      async {
        delayUntil(3.seconds)
        sender.cancelSend() // Unblock the first send.
      },
    )
  }

  @Test
  fun `closing while waiting for a receive traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [_, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          receiver.receive(1)
        }
      },
      async {
        delayUntil(2.seconds)
        assertFailsWith<ConcurrentModificationException> {
          receiver.closeReceiver()
        }
      },
      async {
        delayUntil(3.seconds)
        receiver.cancelReceive() // Unblock the first receive.
      },
    )
  }

  @Test
  fun `closing while waiting for a send traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          sender.sendSomeOrFail(listOf("a"))
        }
      },
      async {
        delayUntil(2.seconds)
        assertFailsWith<ConcurrentModificationException> {
          sender.closeSender()
        }
      },
      async {
        delayUntil(3.seconds)
        sender.cancelSend()
      },
    )
  }

  /**
   * This test exercises a very subtle but important performance optimization. If sender + receiver
   * have different batch sizes (which they usually will), permit multiple of the smaller batches to
   * contribute to the larger batch.
   *
   * The way this works is the transition from `Transferring` to `Idle` state happens when the
   * stream is resumed, not earlier. Also, we must not switch coroutines (by calling `yield`, for
   * example) in our transfer functions.
   */
  @Test
  fun `two sends on a single receive`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        assertThat(receiver.receive(5)).containsExactly("a", "b", "c", "d", "e")
      },
      async {
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(3)
        assertThat(sender.sendSome(listOf("d", "e", "f"))).isEqualTo(2)
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `two receives on a single send`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        assertThat(sender.sendSome(listOf("a", "b", "c", "d", "e", "f"))).isEqualTo(5)
      },
      async {
        assertThat(receiver.receive(3)).containsExactly("a", "b", "c")
        assertThat(receiver.receive(2)).containsExactly("d", "e")
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `sender awaitReceive with nonzero receive`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        sender.awaitReceive()
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(2)
      },
      async {
        assertThat(receiver.receive(2)).containsExactly("a", "b")
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `receiver awaitSend with nonzero send`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        receiver.awaitSend()
        assertThat(receiver.receive(2)).containsExactly("a", "b")
      },
      async {
        delayUntil(2.seconds)
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(2)
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `receiver awaitSend and sender awaitReceive unblocks sender`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        sender.awaitReceive()
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(2)
      },
      async {
        receiver.awaitSend()
        assertThat(receiver.receive(2)).containsExactly("a", "b")
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `sender cancels send from another task`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          sender.sendSome(listOf("a", "b", "c"))
        }
      },
      async {
        delayUntil(2.seconds)
        sender.cancelSend()
      },
      async {
        delayUntil(3.seconds)
        assertThat(sender.sendSome(listOf("d", "e", "f"))).isEqualTo(2)
      },
      async {
        delayUntil(4.seconds)
        assertThat(receiver.receive(2)).containsExactly("d", "e")
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `receiver cancels receive from another task`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          receiver.receive(3)
        }
      },
      async {
        delayUntil(2.seconds)
        receiver.cancelReceive()
      },
      async {
        delayUntil(3.seconds)
        assertThat(receiver.receive(2)).containsExactly("a", "b")
      },
      async {
        delayUntil(4.seconds)
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(2)
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  /**
   * This test demonstrates that elements are lost when a receiver's job is canceled after the
   * sender has sent but before the receiver has received.
   *
   * TODO: API to dispose elements dropped by cancellation.
   */
  @Test
  fun `send and cancel a single receive`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        assertFailsWith<CancellationException> {
          receiver.receive(2)
        }
      },
      async {
        sender.sendSome(listOf("a", "b", "c"))
      },
      async {
        receiver.cancelReceive()
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `send and close a single receive`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        assertThat(receiver.receive(2)).containsExactly("a", "b")
        assertThat(receiver.isSenderClosed()).isTrue()
      },
      async {
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(2)
        sender.closeOrFail()
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  /**
   * We can cancel a send after some of its elements have been delivered. (This is another
   * problematic case because it's unclear to the sender which elements have been transferred.)
   */
  @Test
  fun `receive and cancel a single send`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        assertFailsWith<CancellationException> {
          sender.sendSome(listOf("a", "b", "c"))
        }
      },
      async {
        assertThat(receiver.receive(2)).containsExactly("a", "b")
      },
      async {
        sender.cancelSend()
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `receive and close a single send`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(2)
        assertThat(sender.isReceiverClosed()).isTrue()
      },
      async {
        val result = receiver.receive(2)
        assertThat(result).containsExactly("a", "b")
        receiver.closeOrFail()
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `send returns 0 when receiver is closed`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(sender.sendSome(listOf("a", "b", "c"))).isEqualTo(0)
        assertThat(sender.isReceiverClosed()).isTrue()
      },
      async {
        delayUntil(2.seconds)
        receiver.closeReceiver()
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `receive returns empty list when sender is closed`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.receive(3)).isEmpty()
        assertThat(receiver.isSenderClosed()).isTrue()
      },
      async {
        delayUntil(2.seconds)
        sender.closeSender()
      },
    )

    receiver.closeReceiver()
    sender.closeSender()
  }

  @Test
  fun `stream concurrency`() = runTest {
    val hostThread = TestHostThread()

    val tester = BrevityIntegrationTester(
      hostThread = hostThread,
    )
    val [sender, receiver] = tester.world.guest.streams.create()
    tester.wasmInstance.gc()

    launch(hostThread.dispatcher) {
      for (i in 0 until 50) {
        assertThat(sender.sendSome(listOf("a"))).isEqualTo(1)
      }
      sender.closeSender()
    }
    launch(hostThread.dispatcher) {
      for (i in 0 until 50) {
        assertThat(receiver.receive(1)).containsExactly("a")
      }
      assertThat(receiver.receive(1)).isEmpty()
      receiver.closeReceiver()
    }
  }

  private fun Streams.create(): Pair<StreamSender, StreamReceiver> {
    return when (orientation) {
      Orientation.HostToGuest -> {
        val (sender, receiver) = Stream<String>()
        StreamSenderTester(sender) to createHostGuest(receiver)
      }

      Orientation.GuestToHost -> {
        val [sender, receiver] = createGuestHost()
        sender to StreamReceiverTester(receiver)
      }

      Orientation.HostToHost -> {
        val (sender, receiver) = Stream<String>()
        StreamSenderTester(sender) to StreamReceiverTester(receiver)
      }
    }
  }
}
