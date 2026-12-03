package dev.wasmo.brevity.gradle

import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.gradle.api.file.Directory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

/**
 * Downloads `.wit` files by package name.
 *
 * Each package is downloaded to a corresponding folder, with `:` replaced with `_`. Each folder
 * contains a single file named "package.wit".
 *
 * Note that [WkgFetchTask] can automatically fetch all a package's dependencies. That's the way to
 * go in a situation where we're dealing with real `.wit` files, but here where we need a set of
 * `.wit` files for a named list of packages, it's more straightforward and faster to download them
 * directly.
 */
@CacheableTask
internal abstract class WkgGetTask : AbstractWkgTask("get") {
  init {
    description = "download WIT files from OCI registry"
  }

  @get:Input
  abstract val ociPackages: ListProperty<String>

  @get:OutputDirectory
  internal val witOutputDir: Provider<Directory>
    get() = projectLayout.buildDirectory.dir("brevity/oci-wit")

  @TaskAction
  fun execute() {
    val witOutputDir = witOutputDir.get()
    FileSystem.SYSTEM.deleteRecursively(witOutputDir.asFile.toOkioPath())

    for (packageName in ociPackages.get()) {
      val outputFileName = packageName.replace(":", "_") + "/package.wit"
      val outputPath = witOutputDir.dir(outputFileName).asFile
      outputPath.parentFile.mkdirs()
      wkg(
        listOf(
          "--output",
          outputPath.absolutePath,
          packageName,
        ),
      )
    }
  }
}
