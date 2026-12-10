package wit.wasmo.testing

import kotlin.coroutines.cancellation.CancellationException

fun Outcome.getOrThrow(): String {
  return when (this) {
    is Outcome.Exception -> {
      when (value) {
        Failure.Canceled -> throw CancellationException()
        Failure.ConcurrentModification -> throw ConcurrentModificationException()
        is Failure.IllegalState -> throw IllegalStateException(value.value)
      }
    }

    is Outcome.Success -> value
  }
}

inline fun outcome(block: () -> String): Outcome {
  try {
    return Outcome.Success(block())
  } catch (_: CancellationException) {
    return Outcome.Exception(Failure.Canceled)
  } catch (_: ConcurrentModificationException) {
    return Outcome.Exception(Failure.ConcurrentModification)
  } catch (e: IllegalStateException) {
    return Outcome.Exception(Failure.IllegalState(e.message))
  }
}
