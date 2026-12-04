package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import wit.wasmo.testing.StreamReceiver
import wit.wasmo.testing.StreamSender
import wit.wasmo.testing.Streams

internal class RealStreams : Streams {
  override fun createGuestHost(): Pair<StreamSender, Stream.Receiver<String>> {
    val stream = Stream<String>()
    return StreamSenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<StreamSender, StreamReceiver> {
    val stream = Stream<String>()
    return StreamSenderTester(stream.sender) to StreamReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Stream.Receiver<String>): StreamReceiver =
    StreamReceiverTester(stream)
}
