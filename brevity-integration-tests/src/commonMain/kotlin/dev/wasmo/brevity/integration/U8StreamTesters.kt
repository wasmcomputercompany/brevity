@file:OptIn(ExperimentalUnsignedTypes::class)

package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.receive
import dev.wasmo.brevity.sendSome
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.toByteString
import wit.wasmo.testing.U8Streams.U8ReceiverTester
import wit.wasmo.testing.U8Streams.U8SenderTester

internal class RealU8SenderTester(
  private val sender: Stream.Sender<UByte>,
) : U8SenderTester() {
  @OptIn(ExperimentalUnsignedTypes::class)
  override suspend fun sendSome(
    values: ByteString,
    offset: Int,
    count: Int,
    fast: Boolean,
  ): Int {
    return when {
      fast -> sender.sendSome(values.toByteArray().asUByteArray(), offset, count)
      else -> sender.sendSome(List(count) { index -> values[offset + index].toUByte() })
    }
  }
}

internal class RealU8ReceiverTester(
  private val receiver: Stream.Receiver<UByte>,
) : U8ReceiverTester() {
  override suspend fun receive(
    valuesSize: Int,
    offset: Int,
    count: Int,
    fast: Boolean,
  ): ByteString {
    return when {
      fast -> {
        val result = UByteArray(valuesSize) { '_'.code.toUByte() }
        receiver.receive(result, offset, count)
        result.asByteArray().toByteString()
      }

      else -> {
        Buffer().run {
          write(ByteArray(offset) { '_'.code.toByte() })
          val received = receiver.receive(count)
          write(received.toUByteArray().asByteArray())
          write(ByteArray(valuesSize - offset - received.size) { '_'.code.toByte() })
          readByteString()
        }
      }
    }
  }
}
