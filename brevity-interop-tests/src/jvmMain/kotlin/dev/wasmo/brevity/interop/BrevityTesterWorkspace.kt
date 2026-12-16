package dev.wasmo.brevity.interop

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.source

/**
 * Where testers generate, build, and execute their projects. Testers that share a workspace share
 * the same Kotlin Toolchain project and Cargo workspace.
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
  /** Labels the workspace, typically the test class that owns it. */
  val name: String,
  /** The Cargo workspace is homed at root while the Kotlin Toolchain projects are homed inside. */
  val root: Path = "build/BrevityTester".toPath(),
  private val testRepository: Path = "build/testRepository".toPath(),
) {
  /** Skips unchanged writes and tracks written files so stale files can be swept. */
  val fileSystem: WriteOnlyIfChangedFileSystem = WriteOnlyIfChangedFileSystem(fileSystem)

  private val kotlinProject: Path = root / name

  fun layout(name: String) = ProjectLayout(root = kotlinProject, name = name)

  /**
   * Generates [testers] and builds them together: One Kotlin Toolchain build and one Cargo build,
   * however many testers there are.
   */
  suspend fun build(testers: List<BrevityExecutionTester>) {
    require(testers.all {it.workspace == this})

    coroutineScope {
      launch { generateKotlinProject() }
      launch { generateCargoWorkspace() }
      for (tester in testers) {
        launch { tester.generateAndSweep() }
      }
    }

    val layouts = testers.map { it.layout }
    coroutineScope {
      // Don't run The Kotlin Toolchain in parallel; that's currently broken at the moment.
      // https://kotlinlang.slack.com/archives/C062WG3A7T8/p1787598848694559
      // Instead compile both the guest and host as one build invocation.
      launch {
        // Compile Kotlin Host and Guest
        executeCommand(
          name,
          "compileKotlin",
          kotlinProject,
          "kotlin",
          "build",
          *layouts.flatMap { listOf(it.host.name, it.guest.name) }
            .flatMap { listOf("--module", it) }.toTypedArray(),
        )
        // Package Kotlin Host
        executeCommand(
          name,
          "packageKotlinHost",
          kotlinProject,
          "kotlin",
          "package",
          *layouts.flatMap { listOf("--module", it.host.name) }.toTypedArray(),
        )
      }

      // Compile Rust Guest
      launch {
        // Generate .wasm components from Rust sources
        executeCommand(
          name,
          "compileRust(step=cargo)",
          root,
          "cargo",
          "build",
          "--target=wasm32-wasip3",
          "--release",
          *layouts.flatMap { listOf("--package", it.rustPackage) }.toTypedArray()
        )
      }
    }
  }

  /** Runs [block] on the IO dispatcher and prints if the phase is slow. */
  suspend fun <T> timed(owner: String, phase: String, block: suspend CoroutineScope.() -> T): T {
    val coroutineName = "$owner.$phase"
    return withContext(Dispatchers.IO + CoroutineName(coroutineName)) {
      val start = TimeSource.Monotonic.markNow()
      try {
        block()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        throw StepFailure(owner, phase, e)
      } finally {
        val elapsed = TimeSource.Monotonic.markNow() - start
        if (elapsed > 100.milliseconds) {
          println("$coroutineName took $elapsed")
        }
      }
    }
  }

  /** Generate the common Kotlin project components for this test workspace. */
  private suspend fun generateKotlinProject() {
    timed(name, "generateKotlinProject") {
      fileSystem.createDirectories(kotlinProject)
      fileSystem.write(kotlinProject / "project.yaml") {
        writeUtf8(
          """
          |modules:
          |  - ./*/*-brevity
          |  - ./*/*-guest
          |  - ./*/*-host
          |
          """.trimMargin(),
        )
      }
      fileSystem.write(kotlinProject / "common.module-template.yaml") {
        writeUtf8(
          """
          |settings:
          |  kotlin:
          |    version: 2.5.0
          |  jvm:
          |    jdk:
          |      version: 25
          |
          |repositories:
          |  - mavenLocal
          |
          """.trimMargin(),
        )
      }
      fileSystem.write(kotlinProject / "libs.versions.toml") {
        writeUtf8(
          """
          |[versions]
          |assertk = "0.28.1"
          |brevity = "0-testing"
          |chicory = "1.7.5"
          |coroutines = "1.11.0"
          |okio = "3.18.2"
          |
          |[libraries]
          |assertk = { module = "com.willowtreeapps.assertk:assertk", version.ref = "assertk" }
          |brevity = { module = "dev.wasmo.brevity:brevity", version.ref = "brevity" }
          |brevity-testing = { module = "dev.wasmo.brevity:brevity-testing", version.ref = "brevity" }
          |brevity-wasi = { module = "dev.wasmo.brevity:brevity-wasi", version.ref = "brevity" }
          |brevity-wasi-p1 = { module = "dev.wasmo.brevity:brevity-wasi-p1", version.ref = "brevity" }
          |brevity-wasi-p2 = { module = "dev.wasmo.brevity:brevity-wasi-p2", version.ref = "brevity" }
          |brevity-wasi-p3 = { module = "dev.wasmo.brevity:brevity-wasi-p3", version.ref = "brevity" }
          |chicory-runtime = { module = "com.dylibso.chicory:runtime", version.ref = "chicory" }
          |coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
          |coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
          |okio = { module = "com.squareup.okio:okio", version.ref = "okio" }
          |
          """.trimMargin(),
        )
      }
    }
  }

  /** Generate the common Cargo project components for this test workspace. */
  private suspend fun generateCargoWorkspace() {
    timed(name, "generateCargoWorkspace") {
      fileSystem.createDirectories(root)
      fileSystem.write(root / "Cargo.toml") {
        writeUtf8("""
        |[workspace]
        | resolver = "3"
        | members = ["*/*/rust"]
        |
        """.trimMargin(),
        )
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
        val out = stdout.await().readUtf8()
        val err = stderr.await().readUtf8()
        throw CommandFailure(
          output = out + err,
          message = """
          |expected process $owner.$phase to return normally with 0 but was $exitCode
          |
          |stdout:
          |${out.replace("\n", "\n  ")}
          |
          |stderr:
          |${err.replace("\n", "\n  ")}
          """.trimMargin(),
        )
      }
    }
  }
}

/** A command exited with a failure. [output] is everything printed. */
class CommandFailure(message: String, private val output: String) : AssertionError(message) {
  /** True if the Kotlin Toolchain or Cargo named [layout]'s project as the one that failed. */
  fun blames(layout: ProjectLayout): Boolean {
    return listOf(layout.brevity, layout.host, layout.guest).any { "Task ':${it.name}:" in output } ||
      "could not compile `${layout.rustPackage}`" in output
  }
}

class StepFailure(val owner: String, phase: String, cause: Throwable) : AssertionError("$owner.$phase failed", cause)
