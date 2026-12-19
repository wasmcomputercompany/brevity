@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
@file:OptIn(BrevityInternalApi::class)

package dev.wasmo.brevity

import dev.wasmo.brevity.internal.BrevityInternalApi
import dev.wasmo.brevity.internal.HostBridge
import dev.wasmo.brevity.internal.StreamBinding
import dev.wasmo.brevity.internal.StreamEnd
import dev.wasmo.brevity.internal.StreamEndId
import dev.wasmo.brevity.internal.Waitable
import java.util.concurrent.Semaphore

actual class Stream<T> actual constructor() {
  private val stateLock = Semaphore(1)
  actual val sender = Sender(stateLock, this)
  actual val receiver = Receiver(stateLock, this)

  init {
    this.sender.end.other = receiver.end
    this.receiver.end.other = sender.end
  }

  actual operator fun component1() = sender
  actual operator fun component2() = receiver

  actual class Sender<T> internal constructor(
    stateLock: Semaphore,
    private val stream: Stream<T>,
  ) : Waitable() {
    internal val end = StreamEnd<T>(stateLock, this, StreamEndId.StreamWrite)

    actual val receiverClosed: Boolean
      get() = stream.receiver.end.state == StreamEnd.State.Closed

    actual suspend fun awaitReceive() {
      end.hostTransfer(
        data = StreamEnd.ListSource(listOf()),
        count = 0,
        rendezvous = true,
      )
    }

    actual suspend fun sendSome(values: List<T>): Int {
      return end.hostTransfer(
        data = StreamEnd.ListSource(values),
        count = values.size,
      )
    }

    @BrevityInternalApi
    fun write(address: Int, count: Int): Int {
      return end.guestTransfer(
        address = address,
        count = count,
      )
    }

    @BrevityInternalApi
    fun cancel(): Int {
      return end.guestCancel()
    }

    actual override fun close() {
      end.close()
      super.close()
    }
  }

  actual class Receiver<T> internal constructor(
    stateLock: Semaphore,
    internal val stream: Stream<T>,
  ) : Waitable() {
    internal val end = StreamEnd<T>(stateLock, this, StreamEndId.StreamRead)

    actual val senderClosed: Boolean
      get() = stream.sender.end.state == StreamEnd.State.Closed

    @BrevityInternalApi
    fun initBinding(bridge: HostBridge, binding: StreamBinding<T>) {
      val sender = stream.sender
      val receiver = this

      if (!sender.hasRep && !receiver.hasRep) {
        sender.rep = bridge.putImportedResource(sender)
        sender.hasRep = true

        receiver.rep = bridge.putImportedResource(receiver)
        receiver.hasRep = true
      }

      sender.end.binding = binding
      sender.end.bridge = bridge
      receiver.end.binding = binding
      receiver.end.bridge = bridge
    }

    actual suspend fun awaitSend() {
      end.hostTransfer(
        data = StreamEnd.ListSink(mutableListOf()),
        count = 0,
        rendezvous = true,
      )
    }

    actual suspend fun receive(
      count: Int,
      sink: MutableList<T>,
    ): List<T> {
      end.hostTransfer(
        data = StreamEnd.ListSink(sink),
        count = count,
      )

      return sink
    }

    @BrevityInternalApi
    fun read(address: Int, count: Int): Int {
      return end.guestTransfer(
        address = address,
        count = count,
      )
    }

    @BrevityInternalApi
    fun cancel(): Int {
      return end.guestCancel()
    }

    actual override fun close() {
      end.close()
      super.close()
    }
  }
}

actual suspend fun Stream.Sender<UByte>.sendSome(
  source: UByteArray,
  offset: Int,
  byteCount: Int,
): Int {
  return end.hostTransfer(
    data = StreamEnd.UByteArrayData(source, offset),
    count = byteCount,
  )
}

actual suspend fun Stream.Receiver<UByte>.receive(
  sink: UByteArray,
  offset: Int,
  byteCount: Int,
): Int {
  return end.hostTransfer(
    data = StreamEnd.UByteArrayData(sink, offset),
    count = byteCount,
  )
}

actual suspend fun Stream.Sender<Unit>.sendUnits(count: Int): Int {
  return end.hostTransfer(
    data = StreamEnd.UnitData,
    count = count,
  )
}

actual suspend fun Stream.Receiver<Unit>.receiveUnits(count: Int): Int {
  return end.hostTransfer(
    data = StreamEnd.UnitData,
    count = count,
  )
}
