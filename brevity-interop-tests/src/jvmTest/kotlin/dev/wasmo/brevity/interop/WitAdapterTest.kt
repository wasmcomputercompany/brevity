package dev.wasmo.brevity.interop

import dev.wasmo.brevity.Identifier
import kotlin.test.Test
import okio.Path.Companion.toPath
import org.junit.runner.RunWith

@RunWith(BrevityTesterRunner::class)
class WitAdapterTest {
  private val workspace = BrevityTesterWorkspace(name = this.javaClass.simpleName)

  @Test
  fun happyPath() = BrevityExecutionTester(
    workspace = workspace,
    name = "witAdapterHappyPath",
    rawWitTypeDeclarations = """
      |type datetime = s64;
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{datetime};
      |
      """.trimMargin(),
    extraBrevityFiles = mapOf(
      "src/wit/brevity/testing/RealAdapters.kt".toPath() to """
        |package wit.brevity.testing
        |
        |import dev.wasmo.brevity.WitAdapter
        |import kotlin.time.Instant
        |import wit.brevity.testing.Adapters.TypesDatetime
        |
        |internal object RealAdapters : Adapters {
        |  override val typesDatetime = object : WitAdapter<TypesDatetime, Instant> {
        |    override fun fromWit(wit: TypesDatetime) =
        |      Instant.fromEpochMilliseconds(wit.value)
        |
        |    override fun toWit(value: Instant) =
        |      TypesDatetime(value.toEpochMilliseconds())
        |  }
        |}
        |
        """.trimMargin(),
    ),
    types = listOf(
      SampleType(
        id = Identifier("datetime"),
        witType = "datetime",
        kotlinType = "kotlin.time.Instant",
        kotlinTypeMapping = true,
        rustType = "bindings::Datetime",
        values = listOf(
          SampleValue(
            kotlin = "kotlin.time.Instant.fromEpochSeconds(3_600L)",
            rust = "3600000",
          ),
          SampleValue(
            kotlin = "kotlin.time.Instant.fromEpochSeconds(7_200L)",
            rust = "7200000",
          ),
        ),
      ),
    ),
  )
}
