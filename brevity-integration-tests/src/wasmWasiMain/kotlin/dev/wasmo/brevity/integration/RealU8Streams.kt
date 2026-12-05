package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import wit.wasmo.testing.U8StreamReceiver
import wit.wasmo.testing.U8StreamSender
import wit.wasmo.testing.U8Streams

internal class RealU8Streams : U8Streams {
  override fun createGuestHost(): Pair<U8StreamSender, Stream.Receiver<UByte>> {
    val stream = Stream<UByte>()
    return U8StreamSenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<U8StreamSender, U8StreamReceiver> {
    val stream = Stream<UByte>()
    return U8StreamSenderTester(stream.sender) to U8StreamReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Stream.Receiver<UByte>) =
    U8StreamReceiverTester(stream)
}
