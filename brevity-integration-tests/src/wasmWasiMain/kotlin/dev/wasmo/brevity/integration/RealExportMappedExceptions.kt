package dev.wasmo.brevity.integration

import wit.wasmo.testing.ExportMappedExceptions
import wit.wasmo.testing.Outcome
import wit.wasmo.testing.WasmoTesting
import wit.wasmo.testing.getOrThrow
import wit.wasmo.testing.host
import wit.wasmo.testing.outcome

class RealExportMappedExceptions : ExportMappedExceptions {
  override fun getStringResult(outcome: Outcome) = outcome.getOrThrow()

  override suspend fun asyncGetStringResult(outcome: Outcome) = outcome.getOrThrow()

  override fun getUnitResult(outcome: Outcome) {
    outcome.getOrThrow()
  }

  override suspend fun asyncGetUnitResult(outcome: Outcome) {
    outcome.getOrThrow()
  }

  override fun trampolineGetStringResult(): Outcome {
    return outcome {
      WasmoTesting.host.importMappedExceptions.getStringResult()
    }
  }

  override suspend fun trampolineAsyncGetStringResult(): Outcome {
    return outcome {
      WasmoTesting.host.importMappedExceptions.asyncGetStringResult()
    }
  }

  override fun trampolineGetUnitResult(): Outcome {
    return outcome {
      WasmoTesting.host.importMappedExceptions.getUnitResult()
      "ok"
    }
  }

  override suspend fun trampolineAsyncGetUnitResult(): Outcome {
    return outcome {
      WasmoTesting.host.importMappedExceptions.asyncGetUnitResult()
      "ok"
    }
  }
}
