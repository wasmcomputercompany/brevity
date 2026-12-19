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
import kotlin.Result

actual class Future<T> actual constructor() {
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
    private val future: Future<T>,
  ) : Waitable() {
    internal val end = StreamEnd<T>(stateLock, this, StreamEndId.FutureWrite)

    actual suspend fun complete(value: T) {
      end.hostTransfer(
        data = StreamEnd.ListSource(listOf(value)),
        count = 1,
      )
    }

    @BrevityInternalApi
    fun write(address: Int): Int {
      return end.guestTransfer(
        address = address,
        count = 1,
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
    internal val future: Future<T>,
  ) : Waitable() {
    internal val end = StreamEnd<T>(stateLock, this, StreamEndId.FutureRead)

    /** Memoized result, set to not-null on the first call to [await]. */
    internal var awaitResult: Result<T>? = null

    @BrevityInternalApi
    fun initBinding(bridge: HostBridge, binding: StreamBinding<T>) {
      val sender = future.sender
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

    actual suspend fun await(): T {
      // Note that we use `run {}` instead of `runCatching` because we don't want to cache
      // exceptions. In particular, we don't want to cache CancellationExceptions.
      val awaitResult = this.awaitResult ?: run {
        val list = mutableListOf<T>()

        end.hostTransfer(
          data = StreamEnd.ListSink(list),
          count = 1,
        )

        Result.success(list.single())
      }.also {
        this.awaitResult = it
      }

      return awaitResult.getOrThrow()
    }

    @BrevityInternalApi
    fun read(address: Int): Int {
      return end.guestTransfer(
        address = address,
        count = 1,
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
