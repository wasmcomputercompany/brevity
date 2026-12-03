import org.gradle.internal.file.Deleter
import org.gradle.kotlin.dsl.support.serviceOf

plugins {
  alias(libs.plugins.kotlin.jvm)
  id("dev.wasmo.brevity")
  id("dev.wasmo.brevity-build")
}


brevity {
  customTypeMappings.put("wasmo:uuid/types.uuid@0.1.0", "kotlin.uuid.Uuid")
  customTypeMappings.put("wasi:clocks/wall-clock.datetime@0.2.0", "kotlin.time.Instant")
  worlds.add("wasmo:platform/wasmo")

  publish {
    isWorkspace = true
    config = project.layout.projectDirectory.file("config.toml")
  }
}


tasks {
  // 'wkg publish' to a local path is not idempotent.
  val deleteTestRegistry = register<DefaultTask>("cleanWkgPublish") {
    val projectLayout = serviceOf<ProjectLayout>()
    val deleter = serviceOf<Deleter>()
    doLast {
      val testRegistry = projectLayout.buildDirectory.dir("brevity/wkg/test-registry").get().asFile
      deleter.deleteRecursively(testRegistry)
    }
  }

  val wkgPublish = named("wkgPublish")
  wkgPublish.configure {
    dependsOn(deleteTestRegistry)
  }

  val test = named("test")
  test.configure {
    dependsOn(wkgPublish)
  }
}

dependencies {
  implementation(projects.brevity)
  implementation(libs.okio)
}
