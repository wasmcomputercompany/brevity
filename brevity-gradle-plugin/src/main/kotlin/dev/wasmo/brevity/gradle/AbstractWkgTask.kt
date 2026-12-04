package dev.wasmo.brevity.gradle

import java.io.File
import javax.inject.Inject
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import org.gradle.api.DefaultTask
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.ProjectLayout
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault

/**
 * A task that executes the `wkg` command any number of times.
 *
 * Each subclass creates a working directory with the input `.wit` files, typically copied from
 * `src/commonMain/wit`.
 */
@DisableCachingByDefault(because = "abstract")
internal abstract class AbstractWkgTask(
  private val command: String,
) : DefaultTask() {
  init {
    group = "brevity"
  }

  @get:Inject
  abstract val execOperations: ExecOperations

  @get:Inject
  abstract val projectLayout: ProjectLayout

  /** The wkg `config.toml` file. */
  @get:InputFile
  @get:Optional
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val configToml: RegularFileProperty

  /** The directory that is copied into the wkg working directory. */
  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val witInputDirectory: DirectoryProperty

  /** The wkg working directory. */
  @get:Internal
  protected val wkgDirectory: Provider<Directory>
    get() = projectLayout.buildDirectory.dir("brevity/wkg/$command")

  private var preparedWkgDirectory = false

  protected fun wkg(args: List<String> = listOf()) {
    if (!preparedWkgDirectory) {
      preparedWkgDirectory = true
      val source = witInputDirectory.get().asFile.toOkioPath()
      val target = wkgDirectory.get().asFile.toOkioPath()
      FileSystem.SYSTEM.deleteRecursively(target)
      FileSystem.SYSTEM.createDirectories(target)
      if (FileSystem.SYSTEM.exists(source)) {
        FileSystem.SYSTEM.copyRecursively(
          source = source,
          target = target,
        )
      }
    }

    execOperations.exec {
      workingDir(wkgDirectory)
      commandLine(
        buildList {
          add(probe("wkg"))
          add(command)
          addAll(args)

          if (configToml.isPresent) {
            add("--config")
            add(configToml.get().asFile.absolutePath)
          }
        },
      )
    }
  }

  /**
   * For some inexplicable reason Java’s PATH isn’t resolving
   * certain Rust tools, so we do that manually.
   */
  private fun probe(executableName: String): String = System.getenv("PATH")
    .split(File.pathSeparator)
    .map { File(it, executableName) }
    .firstOrNull { it.canExecute() }
    ?.absolutePath
    ?: executableName
}

internal fun FileSystem.copyRecursively(source: Path, target: Path) {
  for (sourcePath in listRecursively(source)) {
    val targetPath = target / sourcePath.relativeTo(source)
    val metadata = metadata(sourcePath)
    when {
      metadata.isDirectory -> createDirectory(targetPath)

      else -> copy(
        source = sourcePath,
        target = targetPath,
      )
    }
  }
}
