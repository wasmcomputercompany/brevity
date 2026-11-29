package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Future
import dev.wasmo.brevity.Result
import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.okio.StreamSource
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import okio.Buffer
import wit.wasi.cli.v0_3_0.ErrorCode
import wit.wasi.cli.v0_3_0.Stderr
import wit.wasi.cli.v0_3_0.Stdout

/** This calls a [callback] each time data is received. */
class StreamProcessor(
  private val scope: CoroutineScope,
  private val callback: Callback,
) : Stdout, Stderr {
  private var nextStreamId = AtomicLong(1L)

  override fun writeViaStream(
    data_: Stream.Receiver<UByte>,
  ): Future.Receiver<Result<*, ErrorCode>> {
    val [sender, receiver] = Future<Result<*, ErrorCode>>()

    scope.launch {
      StreamSource(data_).use { source ->
        val streamId = nextStreamId.getAndIncrement()
        var streamByteCount = 0L

        val buffer = Buffer()
        while (true) {
          val readByteCount = source.read(buffer, 8192)
          if (readByteCount == -1) break
          streamByteCount += readByteCount
          callback(streamId, buffer, streamByteCount, false)
        }
        callback(streamId, buffer, streamByteCount, true)
      }

      // TODO: implement futures
      if (false) {
        sender.complete(Result.Ok(Unit))
      }
    }

    return receiver
  }

  /**
   * Handles received data on a stream. Implementations should consume the data in the passed-in
   * buffer, either by reading it or by calling [Buffer.clear].
   */
  fun interface Callback {
    suspend operator fun invoke(
      streamId: Long,
      buffer: Buffer,
      byteCount: Long,
      last: Boolean,
    )
  }
}
