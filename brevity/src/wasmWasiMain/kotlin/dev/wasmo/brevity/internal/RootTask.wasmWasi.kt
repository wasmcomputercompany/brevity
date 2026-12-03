@file:OptIn(InternalCoroutinesApi::class)

package dev.wasmo.brevity.internal

import dev.wasmo.brevity.WasmTask
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * A Wasm task is an invocation of an async function.
 */
@BrevityInternalApi
class RootTask(
  val name: String,
) : WasmTask {
  /*
   * This uses the Wasm component model for async features, instead of the kotlinx-coroutines
   * dispatchers which uses WASIp1 APIs.
   */

  private val dispatcher = TaskDispatcher()
  private val subtaskContinuations = mutableMapOf<Int, Continuation<SubtaskState>>()
  private val streamContinuations = mutableMapOf<Int, Continuation<PackedCopyResult>>()

  override val scope: CoroutineScope =
    CoroutineScope(BrevityCoroutineExceptionHandler + dispatcher + CoroutineName(name) + this)
  private val dispatchQueue = ArrayDeque<Pair<CoroutineContext, Runnable>>()

  /**
   * Suspends until the launched subtask completes.
   *
   * @throws CancellationException
   */
  suspend fun awaitSubtaskComplete(packedSubtaskResult: PackedSubtaskResult) {
    var subtaskState = packedSubtaskResult.subtaskState
    while (true) {
      when (subtaskState) {
        SubtaskState.Returned -> return
        SubtaskState.CanceledBeforeStarted, SubtaskState.CanceledBeforeReturned ->
          throw CancellationException()

        SubtaskState.Starting, SubtaskState.Started -> {
          subtaskState = suspendCancellableCoroutine { continuation ->
            subtaskContinuations[packedSubtaskResult.subtaskIndex] = continuation
          }
        }
      }
    }
  }

  /**
   * Suspends until the stream is not blocked.
   *
   * @throws CancellationException
   */
  suspend fun awaitStreamProgress(
    streamEndId: StreamEndId,
    binding: StreamBinding<*>,
    streamIndex: Int,
  ): PackedCopyResult {
    val result = suspendCancellableCoroutine { continuation ->
      streamContinuations[streamIndex] = continuation

      // If the enclosing job is canceled while awaiting progress, cancel the transfer.
      continuation.invokeOnCancellation {
        val cancelResultInt = when (streamEndId) {
          StreamEndId.FutureRead, StreamEndId.StreamRead -> binding.cancelRead(streamIndex)
          StreamEndId.FutureWrite, StreamEndId.StreamWrite -> binding.cancelWrite(streamIndex)
        }
        val cancelResult = PackedCopyResult(cancelResultInt.toUInt())

        // TODO: this posts a runnable to the Task's dispatcher. That won't execute if we're
        //    currently on a different dispatcher. Fix is to use threads to implement suspend.
        if (cancelResult != PackedCopyResult.Blocked) {
          val toResume = streamContinuations.remove(streamIndex) ?: return@invokeOnCancellation
          toResume.resume(cancelResult)
        }
      }
    }
    check(result != PackedCopyResult.Blocked)
    return result
  }

  fun resume(event: Event): PackedAsyncResult {
    when (event) {
      Event.None -> TODO()
      is Event.Subtask -> {
        val continuation = subtaskContinuations.remove(event.subtaskIndex)
          ?: error("unexpected subtask: ${event.subtaskIndex}")
        continuation.resume(event.subtaskState)
      }

      is Event.Stream -> {
        val continuation = streamContinuations.remove(event.index)
          ?: error("unexpected stream: ${event.index}")
        continuation.resume(event.result)
      }

      Event.TaskCancelled -> TODO()
    }

    return runUntilIdle()
  }

  /** Execute all immediately-executable work, and return the new state of the suspended task. */
  fun runUntilIdle(): PackedAsyncResult {
    while (true) {
      val (context, runnable) = dispatchQueue.removeFirstOrNull() ?: break
      try {
        runnable.run()
      } catch (e: Throwable) {
        // TODO: do dispatched runnables call the exception handler automatically?
        val exceptionHandler = context[CoroutineExceptionHandler] ?: throw e
        exceptionHandler.handleException(context, e)
      }
    }

    if (subtaskContinuations.isNotEmpty() || streamContinuations.isNotEmpty()) {
      val waitableSet = newWaitableSet()
      for (waitableIndex in subtaskContinuations.keys) {
        waitableJoin(waitableIndex, waitableSet)
      }
      for (waitableIndex in streamContinuations.keys) {
        waitableJoin(waitableIndex, waitableSet)
      }
      return PackedAsyncResult(CallbackCode.Wait, waitableSet)
    }

    return PackedAsyncResult(CallbackCode.Exit)
  }

  inner class TaskDispatcher : CoroutineDispatcher(), Delay {
    override fun dispatch(
      context: CoroutineContext,
      block: Runnable,
    ) {
      dispatchQueue += context to block
    }

    override fun scheduleResumeAfterDelay(
      timeMillis: Long,
      continuation: CancellableContinuation<Unit>,
    ) {
      scope.launch {
        var resumed = false
        try {
          corePlatform.delay(timeMillis.milliseconds)
          resumed = true
          continuation.resume(Unit)
        } catch (e: CancellationException) {
          if (!resumed) {
            continuation.resume(Unit)
          }
          throw e
        }
      }
    }
  }

  override fun toString() = name
}
