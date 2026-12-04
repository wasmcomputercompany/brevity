package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Future
import wit.wasmo.testing.FutureReceiver
import wit.wasmo.testing.FutureSender
import wit.wasmo.testing.Futures

internal class RealFutures : Futures {
  override fun createGuestHost(): Pair<FutureSender, Future.Receiver<String>> {
    val stream = Future<String>()
    return FutureSenderTester(stream.sender) to stream.receiver
  }

  override fun createGuestGuest(): Pair<FutureSender, FutureReceiver> {
    val stream = Future<String>()
    return FutureSenderTester(stream.sender) to FutureReceiverTester(stream.receiver)
  }

  override fun createHostGuest(stream: Future.Receiver<String>): FutureReceiver =
    FutureReceiverTester(stream)
}
