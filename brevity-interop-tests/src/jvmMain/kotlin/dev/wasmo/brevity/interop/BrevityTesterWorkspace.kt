package dev.wasmo.brevity.interop

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.source

/**
 * Where testers, generate, build and execute their projects. Testers that share a workspace share
 * the same Kotlin Toolchain project and Cargo workspace
 *
 * Brevity's runtime is resolved as 0-testing from build/testRepository. Gradle's jvmTest publishes
 * and syncs it there before running. To run these tests outside of Gradle sync it first:
 *
 * ```
 * ./gradlew :brevity-interop-tests:syncTestRepository
 * ```
 */
class BrevityTesterWorkspace(
  fileSystem: FileSystem = FileSystem.SYSTEM,
  val root: Path = "build/BrevityExecutionTester".toPath(),
  private val testRepository: Path = "build/testRepository".toPath(),
) {
  /** Skips unchanged writes and tracks written files so stale files can be swept. */
  val fileSystem: WriteOnlyIfChangedFileSystem = WriteOnlyIfChangedFileSystem(fileSystem)

  fun layout(name: String) = ProjectLayout(root = root, name = name)

  /** Runs [block] on the IO dispatcher and prints if the phase is slow. */
  suspend fun <T> timed(owner: String, phase: String, block: suspend CoroutineScope.() -> T): T {
    val coroutineName = "$owner.$phase"
    return withContext(Dispatchers.IO + CoroutineName(coroutineName)) {
      val start = TimeSource.Monotonic.markNow()
      try {
        block()
      } finally {
        val elapsed = TimeSource.Monotonic.markNow() - start
        if (elapsed > 100.milliseconds) {
          println("$coroutineName took $elapsed")
        }
      }
    }
  }

  /** Executes [command] in [directory] with the Kotlin Toolchain resolving from [testRepository]. */
  suspend fun executeCommand(
    owner: String,
    phase: String,
    directory: Path,
    vararg command: String
  ) {
    timed(owner, phase) {
      val process = ProcessBuilder()
        .directory(directory.toFile())
        .command(*command)
        .apply {
          val options = listOfNotNull(
            System.getenv("KOTLIN_CLI_JAVA_OPTIONS"),
            "-Dmaven.repo.local=${fileSystem.canonicalize(testRepository)}",
          )
          environment()["KOTLIN_CLI_JAVA_OPTIONS"] = options.joinToString(" ")
        }
        .start()

      val stdout = async {
        Buffer()
          .apply {
            writeAll(process.inputStream.source())
          }
      }

      val stderr = async {
        Buffer()
          .apply {
            writeAll(process.errorStream.source())
          }
      }

      val exitCode = try {
        runInterruptible { process.waitFor() }
      } finally {
        // If this is cancelled don't leave this running.
        process.descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly()
      }
      if (exitCode != 0) {
        stdout.join()
        stderr.join()
        throw AssertionError(
          """
          |expected process $owner.$phase to return normally with 0 but was $exitCode
          |
          |stdout:
          |${stdout.await().readUtf8().replace("\n", "\n  ")}
          |
          |stderr:
          |${stderr.await().readUtf8().replace("\n", "\n  ")}
          """.trimMargin(),
        )
      }
    }
  }
}
