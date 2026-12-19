package dev.wasmo.brevity.internal

import com.dylibso.chicory.runtime.Memory
import dev.wasmo.brevity.HostThread
import java.util.concurrent.Semaphore
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The [stateLock] guards all mutable state in this class. It is necessary for host-host
 * parallelism, where there's no [HostThread] to pin operations to.
 *
 * For host-guest calls, the [stateLock] has no effect - and should never be contended - because
 * there are never parallel accesses to a stream or future.
 */
@BrevityInternalApi
internal class StreamEnd<T>(
  private val stateLock: Semaphore,
  private val waitable: Waitable,
  private val streamEndId: StreamEndId,
) {
  lateinit var other: StreamEnd<T>
  lateinit var binding: StreamBinding<T>
  lateinit var bridge: HostBridge

  /** A continuation to unblock after accessing the deque. */
  private var continuation: CancellableContinuation<Unit>? = null

  var state = State.Idle
    private set

  /** -1 if there's no transfer in progress. */
  private var pos = -1
  private var limit = -1

  /** The current batch of data. */
  private var data: Data<T>? = null

  private val sender: StreamEnd<T>
    get() = when {
      streamEndId.isRead -> other
      else -> this
    }

  private val receiver: StreamEnd<T>
    get() = when {
      streamEndId.isRead -> this
      else -> other
    }

  suspend fun hostTransfer(
    data: Data<T>,
    count: Int,
    rendezvous: Boolean = false,
  ): Int = stateLock.withLock {
    when (state) {
      State.Idle -> {}
      State.FutureDone -> throw IllegalStateException("already complete")
      State.Closed -> throw IllegalStateException("closed")
      else -> throw ConcurrentModificationException()
    }

    if (other.state == State.Closed) return 0
    if (count == 0 && !rendezvous) return 0

    this.state = State.Transferring
    this.pos = 0
    this.limit = count.coerceAtMost(PackedCopyResult.MAX_PROGRESS)
    this.data = data

    // If both ends are State.Transferring, transfer!
    if (other.pos != -1) {
      transferAndResume(
        sender = sender,
        receiver = receiver,
      )
    }

    // Suspend if nothing was transferred.
    try {
      if (state == State.Transferring) {
        suspendCancellableCoroutine { continuation ->
          this.continuation = continuation
          stateLock.release()
        }
        stateLock.acquire()
      }
      return this.pos
    } finally {
      // Transfer complete: become idle again, even if the continuation is canceled.
      finishTransfer()
    }
  }

  fun guestTransfer(
    address: Int,
    count: Int,
  ): Int = stateLock.withUncontendedLock {
    require(address.alignTo(binding.alignment) == address)
    when (state) {
      State.Idle -> {}
      State.FutureDone -> throw IllegalStateException("already complete")
      State.Closed -> throw IllegalStateException("closed")
      else -> throw ConcurrentModificationException()
    }

    if (other.state == State.Closed) {
      return PackedCopyResult(CopyResult.Dropped).value.toInt()
    }

    this.state = State.Transferring
    this.pos = 0
    this.limit = count.coerceAtMost(PackedCopyResult.MAX_PROGRESS)
    this.data = GuestMemory(address)

    // If both ends are State.Transferring, transfer!
    if (other.pos != -1) {
      transferAndResume(
        sender = sender,
        receiver = receiver,
      )
    }

    return takeQueuedEventOrBlocked().p2
  }

  private fun resume(
    newState: State = State.ResumedTransfer,
  ) {
    check(newState == State.ResumedTransfer || newState == State.ResumedCancel)
    when (this.state) {
      State.Transferring -> {
        this.state = newState
      }

      State.ResumedTransfer -> {
        this.state = newState // newState might be State.ResumedCancel.
        return
      }

      State.ResumedCancel -> return
      else -> error("unexpected state")
    }

    if (data !is StreamEnd.GuestMemory) {
      val continuation = this.continuation ?: return
      this.continuation = null
      when (newState) {
        State.ResumedTransfer -> continuation.resume(Unit)
        State.ResumedCancel -> continuation.cancel()
      }
      return
    }

    waitable.enqueueEvent {
      val packedCopyResult = when {
        streamEndId.isFuture -> PackedCopyResult(
          copyResult = when {
            state == State.ResumedTransfer -> CopyResult.Completed
            other.state == State.Closed -> CopyResult.Dropped
            state == State.ResumedCancel -> CopyResult.Canceled
            else -> error("unexpected state")
          },
        )

        else -> PackedCopyResult(
          copyResult = when {
            other.state == State.Closed -> CopyResult.Dropped
            state == State.ResumedCancel -> CopyResult.Canceled
            state == State.ResumedTransfer -> CopyResult.Completed
            else -> error("unexpected state")
          },
          progress = pos,
        )
      }

      finishTransfer()
      Event.Stream(streamEndId, waitable.rep, packedCopyResult)
    }
  }

  fun guestCancel(): Int = stateLock.withUncontendedLock {
    resume(State.ResumedCancel)
    return PackedCopyResult.Blocked.value.toInt()
  }

  private fun takeQueuedEventOrBlocked(): Event.Stream {
    return when (val result = waitable.take()) {
      Event.None -> Event.Stream(streamEndId, waitable.rep, PackedCopyResult.Blocked)
      is Event.Stream -> result
      else -> throw AssertionError()
    }
  }

  private fun finishTransfer() {
    this.state = when {
      this.pos == 1 && streamEndId.isFuture -> State.FutureDone
      else -> State.Idle
    }
    this.pos = -1
    this.limit = -1
    this.data = null
  }

  fun close() = stateLock.withLock {
    when (this.state) {
      State.Idle -> {
        if (streamEndId == StreamEndId.FutureWrite) {
          check(other.state == State.Closed) { "close() without complete()" }
        }
      }

      State.FutureDone -> {}
      State.Closed -> return@withLock
      else -> throw ConcurrentModificationException()
    }
    this.state = State.Closed
    if (other.state == State.Transferring) {
      other.resume()
    }
  }

  private companion object {
    /** Transfers from this sender to [receiver]. */
    @OptIn(BrevityInternalApi::class)
    fun <T> transferAndResume(sender: StreamEnd<T>, receiver: StreamEnd<T>) {
      val senderPos = sender.pos
      val senderLimit = sender.limit
      val receiverPos = receiver.pos
      val receiverLimit = receiver.limit
      check(senderPos != -1 && receiverPos != -1)

      val sendAvailable = senderLimit - senderPos
      val receiveAvailable = receiverLimit - receiverPos
      when {
        sendAvailable > 0 && receiveAvailable > 0 -> {
          val toTransfer = minOf(sendAvailable, receiveAvailable)
          transfer(sender, receiver, toTransfer)
          sender.resume()
          receiver.resume()
        }

        // If the sender did a zero-length send, notify the sender. Note that if BOTH do a zero
        // length op, we notify only the sender. This is asymmetric!
        sendAvailable == 0 -> sender.resume()

        // If the receiver did a zero-length receive, notify the receiver.
        else -> receiver.resume()
      }
    }

    /** Transfer [count] elements from sender to receiver. */
    @OptIn(BrevityInternalApi::class)
    fun <T> transfer(
      sender: StreamEnd<T>,
      receiver: StreamEnd<T>,
      count: Int,
    ) {
      val source = sender.data!!
      val sink = receiver.data!!
      when {
        // Guest to host.
        source is StreamEnd.GuestMemory -> {
          sink.load(
            source = source,
            sourcePos = sender.pos,
            sinkPos = receiver.pos,
            count = count,
          )
        }

        // Host to guest.
        sink is StreamEnd.GuestMemory -> {
          source.store(
            sourcePos = sender.pos,
            sink = sink,
            sinkPos = receiver.pos,
            count = count,
          )
        }

        // Host to host.
        else -> {
          source.transfer(
            sourcePos = sender.pos,
            sink = sink,
            sinkPos = receiver.pos,
            count = count,
          )
        }
      }

      sender.pos += count
      receiver.pos += count
    }
  }

  abstract class Data<T> {
    abstract fun get(pos: Int): T
    abstract fun put(pos: Int, value: T)

    open fun transfer(
      sourcePos: Int,
      sink: Data<T>,
      sinkPos: Int,
      count: Int,
    ) {
      for (i in 0 until count) {
        sink.put(sinkPos + i, get(sourcePos + i))
      }
    }

    open fun store(
      sourcePos: Int,
      sink: StreamEnd<T>.GuestMemory,
      sinkPos: Int,
      count: Int,
    ) {
      for (i in 0 until count) {
        sink.put(sinkPos + i, get(sourcePos + i))
      }
    }

    open fun load(
      source: StreamEnd<T>.GuestMemory,
      sourcePos: Int,
      sinkPos: Int,
      count: Int,
    ) {
      for (i in 0 until count) {
        put(sinkPos + i, source.get(sourcePos + i))
      }
    }
  }

  /** This is an inner class because it needs to know *which memory* it's accessing. */
  inner class GuestMemory(
    val address: Int,
  ) : Data<T>() {
    val memory: Memory
      get() = bridge.memory

    override fun get(pos: Int): T {
      return binding.load(
        address = address + (pos * binding.byteCount),
      )
    }

    override fun put(pos: Int, value: T) {
      binding.store(
        memoryAllocator = bridge.memoryAllocator,
        address = address + (pos * binding.byteCount),
        value_ = value,
      )
    }
  }

  class ListSource<T>(
    val list: List<T>,
  ) : Data<T>() {
    override fun get(pos: Int): T = list[pos]

    override fun put(pos: Int, value: T) {
      error("cannot write a source")
    }
  }

  class ListSink<T>(
    private val list: MutableList<in T>,
  ) : Data<T>() {
    override fun get(pos: Int): T {
      error("cannot read a sink")
    }

    override fun put(pos: Int, value: T) {
      list += value
    }
  }

  class UByteArrayData(
    val array: UByteArray,
    val offset: Int,
  ) : Data<UByte>() {
    override fun get(pos: Int) = array[offset + pos]

    override fun put(pos: Int, value: UByte) {
      array[offset + pos] = value
    }

    override fun load(
      source: StreamEnd<UByte>.GuestMemory,
      sourcePos: Int,
      sinkPos: Int,
      count: Int,
    ) {
      val loaded = source.memory.readBytes(source.address + sourcePos, count)
      loaded.copyInto(array.asByteArray(), offset + sinkPos, 0, count)
    }

    override fun store(
      sourcePos: Int,
      sink: StreamEnd<UByte>.GuestMemory,
      sinkPos: Int,
      count: Int,
    ) {
      sink.memory.write(sink.address + sinkPos, array.asByteArray(), offset + sourcePos, count)
    }

    override fun transfer(
      sourcePos: Int,
      sink: Data<UByte>,
      sinkPos: Int,
      count: Int,
    ) {
      if (sink is UByteArrayData) {
        array.copyInto(
          destination = sink.array,
          destinationOffset = sink.offset + sinkPos,
          startIndex = offset + sourcePos,
          endIndex = offset + sourcePos + count,
        )
      } else {
        super.transfer(sourcePos, sink, sinkPos, count)
      }
    }
  }

  object UnitData : Data<Unit>() {
    override fun get(pos: Int) = Unit

    override fun put(pos: Int, value: Unit) {
    }

    override fun transfer(
      sourcePos: Int,
      sink: Data<Unit>,
      sinkPos: Int,
      count: Int,
    ) {
      if (sink == this) return
      for (i in sinkPos until sinkPos + count) {
        sink.put(i, Unit)
      }
    }

    override fun store(
      sourcePos: Int,
      sink: StreamEnd<Unit>.GuestMemory,
      sinkPos: Int,
      count: Int,
    ) {
    }

    override fun load(
      source: StreamEnd<Unit>.GuestMemory,
      sourcePos: Int,
      sinkPos: Int,
      count: Int,
    ) {
    }
  }

  enum class State {
    /** No transfer in progress. */
    Idle,

    /** Waiting to transfer, with zero elements transferred thus far. */
    Transferring,

    /** Ready to resume. (May transfer more, or change states before resume happens). */
    ResumedTransfer,

    /** The current transfer was canceled. */
    ResumedCancel,

    /** No transfer in progress, and the single element was transferred. */
    FutureDone,

    /** This end has been dropped. */
    Closed,
  }
}
