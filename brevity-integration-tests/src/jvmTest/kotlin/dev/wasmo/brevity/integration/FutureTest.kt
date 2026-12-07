package dev.wasmo.brevity.integration

import app.cash.burst.Burst
import assertk.assertThat
import assertk.assertions.isEqualTo
import dev.wasmo.brevity.Future
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import wit.wasmo.testing.FutureReceiver
import wit.wasmo.testing.FutureSender
import wit.wasmo.testing.Futures

@Burst
class FutureTest(
  private val orientation: Orientation,
) {
  @Test
  fun `await then send`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.await()).isEqualTo("a")
      },
      async {
        delayUntil(2.seconds)
        sender.complete("a")
      },
    )
  }

  @Test
  fun `send then await`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        sender.complete("a")
      },
      async {
        delayUntil(2.seconds)
        assertThat(receiver.await()).isEqualTo("a")
      },
    )
  }

  @Test
  fun `close sender without sending traps`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<IllegalStateException> {
          sender.closeSender()
        }
      },
    )
  }

  @Test
  fun `close receiver then close sender is okay`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        receiver.closeReceiver()
      },
      async {
        delayUntil(2.seconds)
        sender.closeSender()
      },
    )
  }

  @Test
  fun `cancel sender complete then complete`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          sender.complete("a")
        }
      },
      async {
        delayUntil(2.seconds)
        sender.cancelSend()
      },
      async {
        delayUntil(3.seconds)
        assertThat(receiver.await()).isEqualTo("b")
      },
      async {
        delayUntil(4.seconds)
        sender.complete("b")
      },
    )
  }

  @Test
  fun `cancel receiver await then await`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          receiver.await()
        }
      },
      async {
        delayUntil(2.seconds)
        receiver.cancelReceive()
      },
      async {
        delayUntil(3.seconds)
        assertThat(receiver.await()).isEqualTo("a")
      },
      async {
        delayUntil(4.seconds)
        sender.complete("a")
      },
    )
  }

  @Test
  fun `second call to complete throws`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        sender.complete("a")
        assertFailsWith<IllegalStateException> {
          sender.complete("b")
        }
      },
      async {
        delayUntil(2.seconds)
        assertThat(receiver.await()).isEqualTo("a")
      },
    )
  }

  @Test
  fun `await is idempotent`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.await()).isEqualTo("a")
        assertThat(receiver.await()).isEqualTo("a")
      },
      async {
        delayUntil(2.seconds)
        sender.complete("a")
      },
    )
  }

  @Test
  fun `await succeeds after canceled await`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertFailsWith<CancellationException> {
          receiver.await()
        }
      },
      async {
        delayUntil(2.seconds)
        receiver.cancelReceive()
      },
      async {
        delayUntil(3.seconds)
        assertThat(receiver.await()).isEqualTo("a")
      },
      async {
        delayUntil(4.seconds)
        sender.complete("a")
      },
    )
  }

  @Test
  fun `cannot await after close`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        sender.complete("a")
      },
      async {
        delayUntil(2.seconds)
        receiver.closeReceiver()
        assertFailsWith<IllegalStateException> {
          assertThat(receiver.await()).isEqualTo("a")
        }
      },
    )
  }

  @Test
  fun `complete after receiver close returns immediately`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        receiver.closeReceiver()
      },
      async {
        delayUntil(2.seconds)
        sender.complete("a")
        sender.closeSender()
      },
    )
  }

  @Test
  fun `receiver close causes complete to return`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        sender.complete("a")
        sender.closeSender()
      },
      async {
        delayUntil(2.seconds)
        receiver.closeReceiver()
      },
    )
  }

  @Test
  fun `cannot complete after close`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.futures.create()

    awaitAll(
      async {
        delayUntil(1.seconds)
        assertThat(receiver.await()).isEqualTo("a")
        receiver.closeReceiver()
      },
      async {
        delayUntil(2.seconds)
        sender.complete("a")
        sender.closeSender()
        assertFailsWith<IllegalStateException> {
          sender.complete("b")
        }
      },
    )
  }

  private fun Futures.create(): Pair<FutureSender, FutureReceiver> {
    return when (orientation) {
      Orientation.HostToGuest -> {
        val (sender, receiver) = Future<String>()
        FutureSenderTester(sender) to createHostGuest(receiver)
      }

      Orientation.GuestToHost -> {
        val [sender, receiver] = createGuestHost()
        sender to FutureReceiverTester(receiver)
      }

      Orientation.HostToHost -> {
        val (sender, receiver) = Future<String>()
        FutureSenderTester(sender) to FutureReceiverTester(receiver)
      }
    }
  }
}
