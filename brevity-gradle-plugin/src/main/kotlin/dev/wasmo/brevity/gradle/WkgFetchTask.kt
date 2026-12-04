package dev.wasmo.brevity.gradle

import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

@CacheableTask
internal abstract class WkgFetchTask : AbstractWkgTask("fetch") {
  init {
    description = "fetch WIT dependencies for a component"
  }

  @get:OutputDirectory
  internal val wkgOutputDir: Provider<Directory>
    get() = wkgDirectory.map { it.dir("wkg") }

  @get:OutputFile
  internal val wkgLockFile: Provider<RegularFile>
    get() = wkgDirectory.map { it.file("wkg.lock") }

  @TaskAction
  fun execute() {
    if (inputs.files.asFileTree.none { file -> file.name.endsWith(".wit") }) {
      FileSystem.SYSTEM.deleteRecursively(wkgDirectory.get().asFile.toOkioPath())
      return
    }

    wkg()
  }
}
