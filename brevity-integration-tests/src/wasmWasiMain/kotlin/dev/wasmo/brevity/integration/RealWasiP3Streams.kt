package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.currentTask
import dev.wasmo.brevity.okio.StreamSink
import kotlinx.coroutines.launch
import okio.Buffer
import okio.use
import wit.wasi.cli.v0_3_0.Stdout
import wit.wasmo.testing.WasiP3Streams

class RealWasiP3Streams(
  private val stdout: Stdout,
) : WasiP3Streams {
  override suspend fun printSequence(startIndex: Int, endIndex: Int) {
    val [sender, receiver] = Stream<UByte>()

    currentTask()!!.scope.launch {
      StreamSink(sender).use { streamSink ->
        val buffer = Buffer()
        for (i in startIndex until endIndex) {
          buffer.writeUtf8("$i\n")
          streamSink.write(buffer)
        }
      }
    }

    stdout.writeViaStream(receiver)
  }
}
