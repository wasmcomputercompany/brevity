import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.MavenPublishBasePlugin
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.wasm.wasmtime.WasmtimeEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.wasmtime.WasmtimePlugin

plugins {
  alias(libs.plugins.kotlin.multiplatform).apply(false)
  alias(libs.plugins.kotlin.jvm).apply(false)
  alias(libs.plugins.maven.publish).apply(false)
  id("dev.wasmo.brevity-build")
}

allprojects {
  group = "dev.wasmo.brevity"

  // Non-release builds publish with the marker version so the integration tests resolve what this
  // build just built from the test repository. Releases pass this flag.
  version = when {
    hasProperty("brevity.release") -> project.property("brevity.version")!!
    else -> "0-testing"
  }
  plugins.withType<MavenPublishBasePlugin> {
    extensions.configure<PublishingExtension> {
      repositories {
        maven {
          name = "test"
          url = project.rootProject.layout.buildDirectory.dir("localMaven").get().asFile.toURI()
        }
        mavenLocal()
      }
    }
    extensions.configure<MavenPublishBaseExtension> {
      publishToMavenCentral(automaticRelease = true)
      if (project.hasProperty("signingInMemoryKey")) {
        signAllPublications()
      }
      pom {
        name = project.name
        description = "WebAssembly WIT and Components in Kotlin"
        inceptionYear = "2026"
        url = "https://wasmo.com/"
        licenses {
          license {
            name = "The Apache License, Version 2.0"
            url = "http://www.apache.org/licenses/LICENSE-2.0.txt"
            distribution.set("repo")
          }
        }
        developers {
          developer {
            id = "wasmo-team"
            name = "Wasmo Team"
            url = "https://wasmo.com/"
          }
        }
        scm {
          url = "https://github.com/wasmcomputercompany/brevity/"
          connection = "scm:git:git://github.com/wasmcomputercompany/brevity.git"
          developerConnection = "scm:git:ssh://git@github.com/wasmcomputercompany/brevity.git"
        }
      }
    }
  }

  // Don't download wasmtime. We require it on the $PATH.
  @OptIn(ExperimentalWasmDsl::class)
  project.plugins.withType<WasmtimePlugin> {
    val wasmtimeEnvSpec = project.the<WasmtimeEnvSpec>()
    wasmtimeEnvSpec.download.set(false)
    wasmtimeEnvSpec.command.set("wasmtime")
  }
}
