package dev.wasmo.brevity.okio

import dev.wasmo.brevity.Stream
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.Sink
import okio.use

/**
 * Transfers all of this stream to [sink].
 *
 * @param ioDispatcher the dispatcher to use when writing [sink].
 * @return the total number of bytes transferred.
 */
suspend fun Stream.Receiver<UByte>.readAll(
  sink: Sink,
  ioDispatcher: CoroutineContext = EmptyCoroutineContext,
): Long {
  val buffer = Buffer()
  var result = 0L
  StreamSource(this).use { source ->
    while (true) {
      val byteCount = source.read(buffer, 8192)
      if (byteCount == -1) break
      result += byteCount
      withContext(ioDispatcher) {
        sink.write(buffer, byteCount.toLong())
      }
    }
  }
  return result
}
