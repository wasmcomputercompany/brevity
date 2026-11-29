package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import wit.wasmo.testing.Calculator
import wit.wasmo.testing.Stdio
import wit.wasmo.testing.Streams
import wit.wasmo.testing.Streams.ReceiverTester
import wit.wasmo.testing.Streams.SenderTester
import wit.wasmo.testing.U8Streams
import wit.wasmo.testing.U8Streams.U8ReceiverTester
import wit.wasmo.testing.U8Streams.U8SenderTester
import wit.wasmo.testing.UnitStreams
import wit.wasmo.testing.UnitStreams.UnitReceiverTester
import wit.wasmo.testing.UnitStreams.UnitSenderTester
import wit.wasmo.testing.WasmoTesting
import wit.wasmo.testing.guest

/**
 * Note that [EagerInitialization] is necessary to trigger the side effect of initializing the
 * exported worlds.
 */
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

    override val streams: Streams = object : Streams {
      override fun createGuestHost(): Pair<SenderTester, Stream.Receiver<String>> {
        val stream = Stream<String>()
        return RealSenderTester(stream.sender) to stream.receiver
      }

      override fun createGuestGuest(): Pair<SenderTester, ReceiverTester> {
        val stream = Stream<String>()
        return RealSenderTester(stream.sender) to RealReceiverTester(stream.receiver)
      }

      override fun createHostGuest(stream: Stream.Receiver<String>) =
        RealReceiverTester(stream)
    }

    override val u8Streams: U8Streams = object : U8Streams {
      override fun createGuestHost(): Pair<U8SenderTester, Stream.Receiver<UByte>> {
        val stream = Stream<UByte>()
        return RealU8SenderTester(stream.sender) to stream.receiver
      }

      override fun createGuestGuest(): Pair<U8SenderTester, U8ReceiverTester> {
        val stream = Stream<UByte>()
        return RealU8SenderTester(stream.sender) to RealU8ReceiverTester(stream.receiver)
      }

      override fun createHostGuest(stream: Stream.Receiver<UByte>) =
        RealU8ReceiverTester(stream)
    }

    override val unitStreams: UnitStreams = object : UnitStreams {
      override fun createGuestHost(): Pair<UnitSenderTester, Stream.Receiver<Unit>> {
        val stream = Stream<Unit>()
        return RealUnitSenderTester(stream.sender) to stream.receiver
      }

      override fun createGuestGuest(): Pair<UnitSenderTester, UnitReceiverTester> {
        val stream = Stream<Unit>()
        return RealUnitSenderTester(stream.sender) to RealUnitReceiverTester(stream.receiver)
      }

      override fun createHostGuest(stream: Stream.Receiver<Unit>) =
        RealUnitReceiverTester(stream)
    }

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
