package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import wit.wasmo.testing.UnitStreamReceiver
import wit.wasmo.testing.UnitStreamSender
import wit.wasmo.testing.UnitStreams

internal class RealUnitStreams : UnitStreams {
  override fun createGuestHost(): Pair<UnitStreamSender, Stream.Receiver<Unit>> {
    val stream = Stream<Unit>()
    return UnitStreamSenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<UnitStreamSender, UnitStreamReceiver> {
    val stream = Stream<Unit>()
    return UnitStreamSenderTester(stream.sender) to UnitStreamReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Stream.Receiver<Unit>) =
    UnitStreamReceiverTester(stream)
}
