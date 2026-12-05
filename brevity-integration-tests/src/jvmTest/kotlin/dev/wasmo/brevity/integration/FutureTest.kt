package dev.wasmo.brevity.integration

import app.cash.burst.Burst
import assertk.assertThat
import assertk.assertions.isEqualTo
import dev.wasmo.brevity.Future
import kotlin.test.Ignore
import kotlin.test.Test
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
  @Ignore("futures aren't implemented yet")
  fun `happy path`() = runTest {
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

    receiver.closeReceiver()
    sender.closeSender()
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
