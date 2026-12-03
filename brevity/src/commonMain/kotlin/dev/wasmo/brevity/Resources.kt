package dev.wasmo.brevity

import dev.wasmo.brevity.internal.BrevityInternalApi

abstract class Resource : AutoCloseable {
  @BrevityInternalApi
  var hasRep = false

  @BrevityInternalApi
  var rep = Int.MIN_VALUE

  override fun close() {
  }
}
