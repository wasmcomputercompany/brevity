package dev.wasmo.brevity.integration

import assertk.assertThat
import assertk.assertions.isEqualTo
import dev.wasmo.brevity.wasi.p3.RealWasiP3Host
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8
import wit.wasi.cli.v0_3_0.Imports
import wit.wasi.cli.v0_3_0.Stdout

class WasiP3StreamsTest {
  @Test
  fun `happy path`() = runTest {
    val realWasiP3Host = RealWasiP3Host(this, Dispatchers.IO)
    val messages = Channel<ByteString>()
    val stdoutTester = StreamProcessor(this) { _, buffer, _, last ->
      if (last) {
        messages.send(buffer.readByteString())
      }
    }

    val wasiP3 = object : Imports.Host by realWasiP3Host {
      override val stdout: Stdout
        get() = stdoutTester
    }

    val tester = BrevityIntegrationTester(
      wasiP3HostFactory = { wasiP3 },
    )
    tester.world.guest.wasiP3Streams.printSequence(10, 13)

    assertThat(messages.receive()).isEqualTo(
      """
      |10
      |11
      |12
      |
      """.trimMargin().encodeUtf8(),
    )
  }
}

