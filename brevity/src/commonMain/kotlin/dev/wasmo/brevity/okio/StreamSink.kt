@file:OptIn(ExperimentalUnsignedTypes::class)

package dev.wasmo.brevity.okio

import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.sendSome
import okio.Buffer
import okio.Closeable
import okio.IOException
import okio.use

/**
 * Send bytes to a stream.
 */
class StreamSink(
  private val stream: Stream.Sender<UByte>,
) : Closeable {
  private var closed = false
  private val cursor = Buffer.UnsafeCursor()

  /**
   * @throws IOException if the receiver is dropped before the data is transmitted.
   */
  suspend fun write(
    source: Buffer,
    byteCount: Int = source.size.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
  ) {
    check(!closed)
    check(byteCount in 0..source.size)

    var byteCount = byteCount
    source.readUnsafe(cursor).use { cursor ->
      while (byteCount > 0L) {
        cursor.seek(0L)

        val start = cursor.start
        val end = cursor.end
        val count = byteCount.coerceAtMost(end - start)

        val sent = stream.sendSome(cursor.data!!.asUByteArray(), start, count)

        if (sent == 0) throw IOException("receiver dropped")

        source.skip(sent.toLong())
        byteCount -= sent
      }
    }
  }

  override fun close() {
    if (closed) return
    closed = true
    stream.close()
  }
}
