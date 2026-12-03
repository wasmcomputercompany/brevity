package dev.wasmo.brevity.gradle

import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault
internal abstract class WkgPublishTask : AbstractWkgTask("publish") {
  init {
    description = "Package and publish wit interface(s)"
  }

  @get:Input
  @get:Optional
  abstract val inputIsWorkspace: Property<Boolean>

  @TaskAction
  fun execute() {
    wkg(
      buildList {
        if (inputIsWorkspace.getOrElse(false)) {
          add("--workspace")
        }
      },
    )
  }
}
