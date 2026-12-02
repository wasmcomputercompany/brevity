package dev.wasmo.brevity.wasi.p3

import dev.wasmo.brevity.Future
import dev.wasmo.brevity.Result
import dev.wasmo.brevity.Stream
import dev.wasmo.brevity.okio.readAll
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import okio.sink
import wit.wasi.cli.v0_3_0.Environment
import wit.wasi.cli.v0_3_0.ErrorCode
import wit.wasi.cli.v0_3_0.Exit
import wit.wasi.cli.v0_3_0.Imports
import wit.wasi.cli.v0_3_0.Stderr
import wit.wasi.cli.v0_3_0.Stdin
import wit.wasi.cli.v0_3_0.Stdout
import wit.wasi.cli.v0_3_0.TerminalInput
import wit.wasi.cli.v0_3_0.TerminalOutput
import wit.wasi.cli.v0_3_0.TerminalStderr
import wit.wasi.cli.v0_3_0.TerminalStdin
import wit.wasi.cli.v0_3_0.TerminalStdout
import wit.wasi.clocks.v0_3_0.MonotonicClock
import wit.wasi.clocks.v0_3_0.SystemClock
import wit.wasi.clocks.v0_3_0.Timezone
import wit.wasi.filesystem.v0_3_0.Preopens
import wit.wasi.filesystem.v0_3_0.Types as FilesystemTypes
import wit.wasi.random.v0_3_0.Insecure
import wit.wasi.random.v0_3_0.InsecureSeed
import wit.wasi.random.v0_3_0.Random
import wit.wasi.sockets.v0_3_0.IpNameLookup
import wit.wasi.sockets.v0_3_0.Types as SocketsTypes

/**
 * Implement WASI Preview 3.
 *
 * Note: when Rust panics, it checks [environment] for `RUST_BACKTRACE=1`.
 */
class RealWasiP3Host(
  private val scope: CoroutineScope,
  private val ioDispatcher: CoroutineContext,
) : Imports.Host {
  override val environment: Environment = RealEnvironment()
  override val exit: Exit
    get() = TODO("Not yet implemented")
  override val stdin: Stdin
    get() = TODO("Not yet implemented")
  override val stdout: Stdout = object : Stdout {
    override fun writeViaStream(
      data_: Stream.Receiver<UByte>,
    ): Future.Receiver<Result<*, ErrorCode>> {
      val [sender, receiver] = Future<Result<*, ErrorCode>>()
      scope.launch {
        System.out.sink().use { systemErr -> data_.readAll(systemErr, ioDispatcher) }
        sender.complete(Result.Ok(Unit))
      }
      return receiver
    }
  }

  override val stderr: Stderr = object : Stderr {
    override fun writeViaStream(
      data_: Stream.Receiver<UByte>,
    ): Future.Receiver<Result<*, ErrorCode>> {
      val [sender, receiver] = Future<Result<*, ErrorCode>>()
      scope.launch {
        System.err.sink().use { systemErr -> data_.readAll(systemErr, ioDispatcher) }
        sender.complete(Result.Ok(Unit))
      }
      return receiver
    }
  }
  override val terminalInput: TerminalInput
    get() = TODO("Not yet implemented")
  override val terminalOutput: TerminalOutput
    get() = TODO("Not yet implemented")
  override val terminalStdin: TerminalStdin
    get() = TODO("Not yet implemented")
  override val terminalStdout: TerminalStdout
    get() = TODO("Not yet implemented")
  override val terminalStderr: TerminalStderr
    get() = TODO("Not yet implemented")
  override val monotonicClock: MonotonicClock = RealMonotonicClock()
  override val systemClock: SystemClock
    get() = TODO("Not yet implemented")
  override val timezone: Timezone
    get() = TODO("Not yet implemented")
  override val filesystemTypes: FilesystemTypes
    get() = TODO("Not yet implemented")
  override val preopens: Preopens
    get() = TODO("Not yet implemented")
  override val socketsTypes: SocketsTypes
    get() = TODO("Not yet implemented")
  override val ipNameLookup: IpNameLookup
    get() = TODO("Not yet implemented")
  override val random: Random
    get() = TODO("Not yet implemented")
  override val insecure: Insecure
    get() = TODO("Not yet implemented")
  override val insecureSeed: InsecureSeed
    get() = TODO("Not yet implemented")
}

