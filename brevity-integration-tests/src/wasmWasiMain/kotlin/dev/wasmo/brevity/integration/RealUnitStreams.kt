package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import wit.wasmo.testing.UnitStreams

internal class RealUnitStreams : UnitStreams {
  override fun createGuestHost(): Pair<UnitStreams.UnitSenderTester, Stream.Receiver<Unit>> {
    val stream = Stream<Unit>()
    return RealUnitSenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<UnitStreams.UnitSenderTester, UnitStreams.UnitReceiverTester> {
    val stream = Stream<Unit>()
    return RealUnitSenderTester(stream.sender) to RealUnitReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Stream.Receiver<Unit>) =
    RealUnitReceiverTester(stream)
}
