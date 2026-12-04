package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Result
import kotlin.coroutines.cancellation.CancellationException
import wit.wasmo.testing.Failure

fun <T> Throwable.toResultOrNull(): Result<T, Failure>? {
  return when (this) {
    is CancellationException -> Result.Error(Failure.Canceled)
    is ConcurrentModificationException -> Result.Error(Failure.ConcurrentModification)
    is IllegalStateException -> Result.Error(Failure.IllegalState(message))
    else -> null
  }
}

fun <T> Result<T, Failure>.getOrThrow(): T {
  when (this) {
    is Result.Error -> when (val error = this.value) {
      Failure.Canceled -> throw CancellationException()
      Failure.ConcurrentModification -> throw ConcurrentModificationException()
      is Failure.IllegalState -> throw IllegalStateException(error.value)
    }

    is Result.Ok -> return this.value
  }
}
