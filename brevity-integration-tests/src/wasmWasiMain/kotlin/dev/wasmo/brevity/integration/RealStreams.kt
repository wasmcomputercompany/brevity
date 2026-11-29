package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import wit.wasmo.testing.Streams

internal class RealStreams : Streams {
  override fun createGuestHost(): Pair<Streams.SenderTester, Stream.Receiver<String>> {
    val stream = Stream<String>()
    return RealSenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<Streams.SenderTester, Streams.ReceiverTester> {
    val stream = Stream<String>()
    return RealSenderTester(stream.sender) to RealReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Stream.Receiver<String>) =
    RealReceiverTester(stream)
}
