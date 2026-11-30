package dev.wasmo.brevity.integration

import app.cash.burst.Burst
import assertk.assertThat
import assertk.assertions.isEqualTo
import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.integration.StreamsTest.Orientation
import kotlin.test.Test
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.encodeUtf8
import wit.wasmo.testing.U8Streams
import wit.wasmo.testing.U8Streams.U8ReceiverTester
import wit.wasmo.testing.U8Streams.U8SenderTester

/** ByteArray streams are a special case because we have special functions for them. */
@Burst
class ByteArrayStreamsTest(
  private val orientation: Orientation,
) {
  @Test
  fun `send and receive equal sized small batches`(
    fastSend: Boolean = true,
    fastReceive: Boolean = true,
  ) = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.u8Streams.create()

    val send5 = async {
      sender.sendSome("abcdefghij".encodeUtf8(), 3, 5, fastSend)
    }
    val receive5 = receiver.receive(10, 2, 5, fastReceive)
    assertThat(send5.await()).isEqualTo(5)
    assertThat(receive5).isEqualTo("__defgh___".encodeUtf8())

    receiver.close()
    sender.close()
  }

  @Test
  fun `send small batch and receive large batch`(
    fastSend: Boolean = true,
    fastReceive: Boolean = true,
  ) = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.u8Streams.create()

    val send3 = async {
      sender.sendSome("abcdefghij".encodeUtf8(), 5, 3, fastSend)
    }
    val receive5 = receiver.receive(10, 2, 5, fastReceive)
    assertThat(send3.await()).isEqualTo(3)
    assertThat(receive5).isEqualTo("__fgh_____".encodeUtf8())

    receiver.close()
    sender.close()
  }

  @Test
  fun `send large batch and receive small batch`(
    fastSend: Boolean = false,
    fastReceive: Boolean = true,
  ) = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.u8Streams.create()

    val send5 = async {
      sender.sendSome("abcdefghij".encodeUtf8(), 3, 5, fastSend)
    }
    val receive3 = receiver.receive(10, 2, 3, fastReceive)
    assertThat(send5.await()).isEqualTo(3)
    assertThat(receive3).isEqualTo("__def_____".encodeUtf8())

    receiver.close()
    sender.close()
  }

  @Test
  fun `two sends on a single receive`(
    fastSend: Boolean = false,
    fastReceive: Boolean = true,
  ) = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.u8Streams.create()

    val receive5 = async {
      receiver.receive(10, 2, 5, fastReceive)
    }
    val sendAbcAndDef = async {
      val abc = sender.sendSome("---abc--".encodeUtf8(), 3, 3, fastSend)
      val def = sender.sendSome("-def----".encodeUtf8(), 1, 3, fastSend)
      return@async abc + def
    }
    assertThat(receive5.await()).isEqualTo("__abcde___".encodeUtf8())
    assertThat(sendAbcAndDef.await()).isEqualTo(5)

    receiver.close()
    sender.close()
  }

  @Test
  fun `two receives on a single send`(
    fastSend: Boolean = false,
    fastReceive: Boolean = true,
  ) = runTest {
    val tester = BrevityIntegrationTester()
    val [sender, receiver] = tester.world.guest.u8Streams.create()

    val sendAbcdef = async {
      sender.sendSome("abcdefghij".encodeUtf8(), 2, 5, fastSend)
    }
    val receiveCdeAndFg = async {
      val receiveCde = receiver.receive(10, 3, 3, fastReceive)
      val receiveFg = receiver.receive(10, 4, 4, fastReceive)
      return@async receiveCde to receiveFg
    }
    val [cde, fg] = receiveCdeAndFg.await()
    assertThat(cde).isEqualTo("___cde____".encodeUtf8())
    assertThat(fg).isEqualTo("____fg____".encodeUtf8())
    assertThat(sendAbcdef.await()).isEqualTo(5)

    receiver.close()
    sender.close()
  }


  private fun U8Streams.create(): Pair<U8SenderTester, U8ReceiverTester> {
    return when (orientation) {
      Orientation.HostToGuest -> {
        val (sender, receiver) = Stream<UByte>()
        RealU8SenderTester(sender) to createHostGuest(receiver)
      }

      Orientation.GuestToHost -> {
        val [sender, receiver] = createGuestHost()
        sender to RealU8ReceiverTester(receiver)
      }

      Orientation.HostToHost -> {
        val [sender, receiver] = Stream<UByte>()
        RealU8SenderTester(sender) to RealU8ReceiverTester(receiver)
      }
    }
  }
}
