package dev.wasmo.brevity.integration

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import wit.wasi.cli.v0_3_0.Imports
import wit.wasi.cli.v0_3_0.host
import wit.wasmo.testing.Calculator
import wit.wasmo.testing.Futures
import wit.wasmo.testing.Stdio
import wit.wasmo.testing.Streams
import wit.wasmo.testing.Types
import wit.wasmo.testing.U8Streams
import wit.wasmo.testing.UnitStreams
import wit.wasmo.testing.WasiP3Streams
import wit.wasmo.testing.WasmoTesting
import wit.wasmo.testing.guest

/**
 * Note that [EagerInitialization] is necessary to trigger the side effect of initializing the
 * exported worlds.
 */
@Suppress("DEPRECATION") // https://youtrack.jetbrains.com/issue/KT-63218
@OptIn(ExperimentalStdlibApi::class)
@EagerInitialization
val actuallyInitialize = run {
  WasmoTesting.guest = object : WasmoTesting.Guest {
    override fun concat(a: String, b: String): String {
      return a + b
    }

    override val calculator = object : Calculator {
      override fun multiply(a: Long, b: Long) = a * b
    }

    override val stdio = object : Stdio {
      override fun printGreeting(name: String) {
        println("Hello, $name")
      }

      override fun printError(name: String) {
        val exception = Exception("boom, $name!")
        exception.printStackTrace()
      }
    }

    override fun sum(a: Long, b: Long): Long {
      return a + b
    }

    override val exportMappedExceptions = RealExportMappedExceptions()

    override val futures: Futures = RealFutures()

    override val streams: Streams = RealStreams()

    override val testingTypes: Types = object : Types {
      override fun stringMap(entries: List<Pair<String, String>>) =
        RealStringMap(entries.toMap())

      override fun stringMapEmpty() = RealStringMap(mapOf())
    }

    override val u8Streams: U8Streams = RealU8Streams()

    override val unitStreams: UnitStreams = RealUnitStreams()

    override val wasiP3Streams: WasiP3Streams
      get() = RealWasiP3Streams(Imports.host.stdout)

    override suspend fun parallelSleep(coroutineCount: UInt, durationMillis: ULong) {
      coroutineScope {
        for (i in 0U until coroutineCount) {
          launch {
            delay(durationMillis.toLong().milliseconds)
          }
        }
      }
    }
  }
}
