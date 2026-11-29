package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import wit.wasmo.testing.U8Streams

internal class RealU8Streams : U8Streams {
  override fun createGuestHost(): Pair<U8Streams.U8SenderTester, Stream.Receiver<UByte>> {
    val stream = Stream<UByte>()
    return RealU8SenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<U8Streams.U8SenderTester, U8Streams.U8ReceiverTester> {
    val stream = Stream<UByte>()
    return RealU8SenderTester(stream.sender) to RealU8ReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Stream.Receiver<UByte>) =
    RealU8ReceiverTester(stream)
}
