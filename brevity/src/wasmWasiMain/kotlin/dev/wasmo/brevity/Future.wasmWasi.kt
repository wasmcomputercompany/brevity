@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
@file:OptIn(BrevityInternalApi::class)

package dev.wasmo.brevity

import dev.wasmo.brevity.internal.BrevityInternalApi
import dev.wasmo.brevity.internal.Loader
import dev.wasmo.brevity.internal.Storer
import dev.wasmo.brevity.internal.StreamBinding
import dev.wasmo.brevity.internal.StreamEnd
import dev.wasmo.brevity.internal.StreamEndId
import kotlin.Result
import kotlinx.coroutines.CompletableDeferred

actual class Future<T> actual constructor() {
  internal val deferredBinding = CompletableDeferred<StreamBinding<T>>()

  actual val sender = Sender(this, deferredBinding)
  actual val receiver = Receiver(this, deferredBinding)

  actual operator fun component1(): Sender<T> = sender
  actual operator fun component2(): Receiver<T> = receiver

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
    private val future: Future<T>,
    deferredBinding: CompletableDeferred<StreamBinding<T>>,
  ) : Resource() {
    internal val end = StreamEnd<T>(deferredBinding, this, StreamEndId.FutureWrite)

    actual suspend fun complete(value: T) {
      end.write(
        count = 1,
        storer = Storer.ValueStorer(value),
      )
    }

    actual override fun close() {
      end.close()
    }
  }

  actual class Receiver<T> internal constructor(
    private val future: Future<T>,
    deferredBinding: CompletableDeferred<StreamBinding<T>>,
  ) : Resource() {
    internal val end = StreamEnd<T>(deferredBinding, this, StreamEndId.FutureRead)

    /** Memoized result, set to not-null on the first call to [await]. */
    internal var awaitResult: Result<T>? = null

    @BrevityInternalApi
    fun initBinding(streamBinding: StreamBinding<T>) {
      future.initBinding(streamBinding)
    }

    actual suspend fun await(): T {
      // Note that we use `run {}` instead of `runCatching` because we don't want to cache
      // exceptions. In particular, we don't want to cache CancellationExceptions.
      val awaitResult = this.awaitResult ?: run {
        val loader = Loader.ValueLoader<T>()
        val count = end.read(
          count = 1,
          loader = loader,
        )
        check(count == 1) { "closed by sender" }
        Result.success(loader.value as T)
      }.also {
        this.awaitResult = it
      }

      return awaitResult.getOrThrow()
    }

    actual override fun close() {
      end.close()
    }
  }
}
