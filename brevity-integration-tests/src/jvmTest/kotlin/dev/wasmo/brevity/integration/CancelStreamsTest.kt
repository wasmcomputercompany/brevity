package dev.wasmo.brevity.integration

import app.cash.burst.Burst
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.integration.StreamsTest.Orientation
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import wit.wasmo.testing.Streams

@Burst
class CancelStreamsTest(
  private val orientation: Orientation,
) {
  @Test
  fun `sender cancels send from another task`() = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.streams.create()

    val sendAbcAndDef = async {
      assertFailsWith<CancellationException> {
        delayUntil(1.seconds)
        sender.sendSome(listOf("a", "b", "c"))
      }

      delayUntil(3.seconds)
      sender.sendSome(listOf("d", "e", "f"))
    }

    delayUntil(2.seconds)
    sender.cancelSend()

    delayUntil(4.seconds)
    val receiveDe = receiver.receive(2)

    assertThat(sendAbcAndDef.await()).isEqualTo(2)
    assertThat(receiveDe).containsExactly("d", "e")

    receiver.closeReceiver()
    sender.closeSender()
  }

  private suspend fun TestScope.delayUntil(time: Duration) {
    delay(time - testScheduler.currentTime.milliseconds)
  }

  private fun Streams.create(): Pair<Streams.SenderTester, Streams.ReceiverTester> {
    return when (orientation) {
      Orientation.HostToGuest -> {
        val (sender, receiver) = Stream<String>()
        RealSenderTester(sender) to createHostGuest(receiver)
      }

      Orientation.GuestToHost -> {
        val [sender, receiver] = createGuestHost()
        sender to RealReceiverTester(receiver)
      }

      Orientation.HostToHost -> {
        val (sender, receiver) = Stream<String>()
        RealSenderTester(sender) to RealReceiverTester(receiver)
      }
    }
  }
}
