package wit.wasmo.testing

import dev.wasmo.brevity.WitAdapter
import kotlin.coroutines.cancellation.CancellationException

internal object RealAdapters : Adapters {
  override val typesFailure = object : WitAdapter<Failure, Exception> {
    override fun toWit(value: Exception): Failure {
      return when (value) {
        is CancellationException -> Failure.Canceled
        is ConcurrentModificationException -> Failure.ConcurrentModification
        is IllegalStateException -> Failure.IllegalState(value.message)
        else -> Failure.IllegalState("unexpected exception")
      }
    }

    override fun fromWit(wit: Failure): Exception {
      return when (wit) {
        Failure.Canceled -> CancellationException()
        Failure.ConcurrentModification -> ConcurrentModificationException()
        is Failure.IllegalState -> IllegalStateException(wit.value)
      }
    }
  }
}
