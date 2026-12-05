package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.receiveUnits
import dev.wasmo.brevity.sendUnits
import wit.wasmo.testing.UnitStreamReceiver
import wit.wasmo.testing.UnitStreamSender

internal class UnitStreamSenderTester(
  private val sender: Stream.Sender<Unit>,
) : UnitStreamSender() {
  override suspend fun sendSome(count: Int, fast: Boolean): Int {
    return when {
      fast -> sender.sendUnits(count)
      else -> sender.sendSome(List(count) { Unit })
    }
  }
}

internal class UnitStreamReceiverTester(
  private val receiver: Stream.Receiver<Unit>,
) : UnitStreamReceiver() {
  override suspend fun receive(count: Int, fast: Boolean): Int {
    return when {
      fast -> receiver.receiveUnits(count)
      else -> receiver.receive(count).size
    }
  }
}
