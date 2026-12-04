@file:OptIn(
  BrevityInternalApi::class,
  UnsafeWasmMemoryApi::class,
  ExperimentalWasmInterop::class,
)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package dev.wasmo.brevity

import dev.wasmo.brevity.internal.BrevityInternalApi
import dev.wasmo.brevity.internal.Loader
import dev.wasmo.brevity.internal.Storer
import dev.wasmo.brevity.internal.StreamBinding
import dev.wasmo.brevity.internal.StreamEndId
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi
import kotlinx.coroutines.CompletableDeferred

actual class Stream<T> {
  internal val deferredBinding = CompletableDeferred<StreamBinding<T>>()

  actual val sender = Sender(this, deferredBinding)
  actual val receiver = Receiver(this, deferredBinding)

  actual constructor()

  actual operator fun component1() = sender
  actual operator fun component2() = receiver

  @BrevityInternalApi
  fun initBinding(binding: StreamBinding<T>) {
    if (!sender.hasRep && !receiver.hasRep) {
      val streamIds = binding.new()
      sender.end.initRep((streamIds ushr 32).toInt())
      receiver.end.initRep(streamIds.toInt())
    }

    deferredBinding.complete(binding)
  }

  actual class Sender<T> internal constructor(
    private val stream: Stream<T>,
    deferredBinding: CompletableDeferred<StreamBinding<T>>,
  ) : Resource() {
    internal val end = StreamEnd<T>(deferredBinding, this, StreamEndId.StreamWrite)

    actual val receiverClosed: Boolean
      get() = end.peerClosed

    actual suspend fun awaitReceive() {
      end.write(
        count = 0,
        storer = Storer.ListStorer(listOf()),
        rendezvous = true,
      )
    }

    actual suspend fun sendSome(values: List<T>): Int {
      return end.write(
        count = values.size,
        storer = Storer.ListStorer(values),
      )
    }


    actual override fun close() {
      end.close()
    }
  }

  actual class Receiver<T> internal constructor(
    private val stream: Stream<T>,
    deferredBinding: CompletableDeferred<StreamBinding<T>>,
  ) : Resource() {
    internal val end = StreamEnd<T>(deferredBinding, this, StreamEndId.StreamRead)

    actual val senderClosed: Boolean
      get() = end.peerClosed

    @BrevityInternalApi
    fun initBinding(binding: StreamBinding<T>) {
      stream.initBinding(binding)
    }

    actual suspend fun awaitSend() {
      end.read(
        count = 0,
        loader = Loader.ListLoader(),
        rendezvous = true,
      )
    }

    actual suspend fun receive(count: Int): List<T> {
      val loader = Loader.ListLoader<T>()
      end.read(
        count = count,
        loader = loader,
      )
      return loader.list
    }

    actual override fun close() {
      end.close()
    }
  }
}

actual suspend fun Stream.Sender<UByte>.sendSome(
  source: UByteArray,
  offset: Int,
  byteCount: Int,
): Int {
  return end.write(
    count = byteCount,
    storer = Storer.UByteArrayStorer(source, offset, byteCount),
  )
}

actual suspend fun Stream.Receiver<UByte>.receive(
  sink: UByteArray,
  offset: Int,
  byteCount: Int,
): Int {
  return end.read(
    count = byteCount,
    loader = Loader.UByteArrayLoader(sink, offset),
  )
}

actual suspend fun Stream.Sender<Unit>.sendUnits(count: Int): Int {
  return end.write(
    count = count,
    storer = Storer.UnitStorer,
  )
}

actual suspend fun Stream.Receiver<Unit>.receiveUnits(count: Int): Int {
  return end.read(
    count = count,
    loader = Loader.UnitLoader,
  )
}
