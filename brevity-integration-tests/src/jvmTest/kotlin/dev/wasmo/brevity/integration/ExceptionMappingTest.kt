package dev.wasmo.brevity.integration

import app.cash.burst.Burst
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import wit.wasmo.testing.Failure
import wit.wasmo.testing.Outcome

/**
 * Exercise 4 different calling patterns: async vs. not, result value vs. not.
 *
 * For each pattern call with success and two different exception types.
 */
@Burst
class ExceptionMappingTest {
  @Test
  fun `export get string result`() = runTest {
    val tester = BrevityIntegrationTester()
    val service = tester.world.guest.exportMappedExceptions
    assertThat(service.getStringResult(Outcome.Success("a"))).isEqualTo("a")
    assertFailsWith<CancellationException> {
      service.getStringResult(Outcome.Exception(Failure.Canceled))
    }
    assertThat(
      assertFailsWith<IllegalStateException> {
        service.getStringResult(Outcome.Exception(Failure.IllegalState("boom!")))
      },
    ).hasMessage("boom!")
  }

  @Test
  fun `export async get string result`() = runTest {
    val tester = BrevityIntegrationTester()
    val service = tester.world.guest.exportMappedExceptions
    assertThat(service.asyncGetStringResult(Outcome.Success("a"))).isEqualTo("a")
    assertFailsWith<CancellationException> {
      service.asyncGetStringResult(Outcome.Exception(Failure.Canceled))
    }
    assertThat(
      assertFailsWith<IllegalStateException> {
        service.asyncGetStringResult(Outcome.Exception(Failure.IllegalState("boom!")))
      },
    ).hasMessage("boom!")
  }

  @Test
  fun `export get unit result`() = runTest {
    val tester = BrevityIntegrationTester()
    val service = tester.world.guest.exportMappedExceptions
    assertThat(service.getUnitResult(Outcome.Success("a"))).isEqualTo(Unit)
    assertFailsWith<CancellationException> {
      service.getUnitResult(Outcome.Exception(Failure.Canceled))
    }
    assertThat(
      assertFailsWith<IllegalStateException> {
        service.getUnitResult(Outcome.Exception(Failure.IllegalState("boom!")))
      },
    ).hasMessage("boom!")
  }

  @Test
  fun `export async get unit result`() = runTest {
    val tester = BrevityIntegrationTester()
    val service = tester.world.guest.exportMappedExceptions
    assertThat(service.asyncGetUnitResult(Outcome.Success("a"))).isEqualTo(Unit)
    assertFailsWith<CancellationException> {
      service.asyncGetUnitResult(Outcome.Exception(Failure.Canceled))
    }
    assertThat(
      assertFailsWith<IllegalStateException> {
        service.asyncGetUnitResult(Outcome.Exception(Failure.IllegalState("boom!")))
      },
    ).hasMessage("boom!")
  }

  @Test
  fun `import get string result`() = runTest {
    val tester = BrevityIntegrationTester()
    val host = tester.host.importMappedExceptions
    val service = tester.world.guest.exportMappedExceptions

    host.nextOutcome = Outcome.Success("a")
    assertThat(service.trampolineGetStringResult()).isEqualTo(host.nextOutcome)

    host.nextOutcome = Outcome.Exception(Failure.Canceled)
    assertThat(service.trampolineGetStringResult()).isEqualTo(host.nextOutcome)

    host.nextOutcome = Outcome.Exception(Failure.IllegalState("boom!"))
    assertThat(service.trampolineGetStringResult()).isEqualTo(host.nextOutcome)
  }

  @Test
  fun `import async get string result`() = runTest {
    val tester = BrevityIntegrationTester()
    val host = tester.host.importMappedExceptions
    val service = tester.world.guest.exportMappedExceptions

    host.nextOutcome = Outcome.Success("a")
    assertThat(service.trampolineAsyncGetStringResult()).isEqualTo(host.nextOutcome)

    host.nextOutcome = Outcome.Exception(Failure.Canceled)
    assertThat(service.trampolineAsyncGetStringResult()).isEqualTo(host.nextOutcome)

    host.nextOutcome = Outcome.Exception(Failure.IllegalState("boom!"))
    assertThat(service.trampolineAsyncGetStringResult()).isEqualTo(host.nextOutcome)
  }

  @Test
  fun `import get unit result`() = runTest {
    val tester = BrevityIntegrationTester()
    val host = tester.host.importMappedExceptions
    val service = tester.world.guest.exportMappedExceptions

    host.nextOutcome = Outcome.Success("unused")
    assertThat(service.trampolineGetUnitResult()).isEqualTo(Outcome.Success("ok"))

    host.nextOutcome = Outcome.Exception(Failure.Canceled)
    assertThat(service.trampolineGetUnitResult()).isEqualTo(host.nextOutcome)

    host.nextOutcome = Outcome.Exception(Failure.IllegalState("boom!"))
    assertThat(service.trampolineGetUnitResult()).isEqualTo(host.nextOutcome)
  }

  @Test
  fun `import async get unit result`() = runTest {
    val tester = BrevityIntegrationTester()
    val host = tester.host.importMappedExceptions
    val service = tester.world.guest.exportMappedExceptions

    host.nextOutcome = Outcome.Success("unused")
    assertThat(service.trampolineAsyncGetUnitResult()).isEqualTo(Outcome.Success("ok"))

    host.nextOutcome = Outcome.Exception(Failure.Canceled)
    assertThat(service.trampolineAsyncGetUnitResult()).isEqualTo(host.nextOutcome)

    host.nextOutcome = Outcome.Exception(Failure.IllegalState("boom!"))
    assertThat(service.trampolineAsyncGetUnitResult()).isEqualTo(host.nextOutcome)
  }
}
