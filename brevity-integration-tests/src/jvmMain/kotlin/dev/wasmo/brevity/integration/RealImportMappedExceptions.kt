package dev.wasmo.brevity.integration

import wit.wasmo.testing.ImportMappedExceptions
import wit.wasmo.testing.Outcome
import wit.wasmo.testing.getOrThrow

class RealImportMappedExceptions : ImportMappedExceptions {
  var nextOutcome: Outcome = Outcome.Success("ok")

  override fun getStringResult(): String {
    return nextOutcome.getOrThrow()
  }

  override suspend fun asyncGetStringResult(): String {
    return nextOutcome.getOrThrow()
  }

  override fun getUnitResult() {
    nextOutcome.getOrThrow()
  }

  override suspend fun asyncGetUnitResult() {
    nextOutcome.getOrThrow()
  }
}
