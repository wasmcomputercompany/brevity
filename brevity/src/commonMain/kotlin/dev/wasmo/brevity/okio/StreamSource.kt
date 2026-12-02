@file:OptIn(ExperimentalUnsignedTypes::class)

package dev.wasmo.brevity.okio

import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.receive
import okio.Buffer
import okio.Closeable
import okio.use

/**
 * Receive bytes from a stream.
 */
class StreamSource(
  private val stream: Stream.Receiver<UByte>,
) : Closeable {
  private var closed = false
  private val cursor = Buffer.UnsafeCursor()

  /** Returns -1 when the stream is exhausted. */
  suspend fun read(sink: Buffer, byteCount: Int): Int {
    check(!closed)
    check(byteCount >= 0)

    if (byteCount == 0) return 0

    sink.readAndWriteUnsafe(cursor).use { cursor ->
      val oldSize = sink.size
      val newCapacity = cursor.expandBuffer(1).toInt()
      val received = stream.receive(
        sink = cursor.data!!.asUByteArray(),
        offset = cursor.start,
        byteCount = byteCount.coerceAtMost(newCapacity),
      )
      cursor.resizeBuffer(oldSize + received)

      return when {
        received == 0 -> -1
        else -> received
      }
    }
  }

  override fun close() {
    if (closed) return
    closed = true
    stream.close()
  }
}
