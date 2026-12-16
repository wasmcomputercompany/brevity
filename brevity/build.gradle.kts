plugins {
  id("org.jetbrains.kotlin.multiplatform")
  id("dev.wasmo.brevity-build")
}

brevityBuild {
  library(jvm = true, wasm = true)
  publish()
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(libs.okio)
        implementation(libs.kotlinx.coroutines.core)
      }
    }
    jvmMain {
      dependencies {
        api(libs.chicory.runtime)
      }
    }
    jvmTest {
      dependencies {
        api(projects.brevityTesting)
        api(libs.kotlinx.coroutines.test)
      }
    }
  }
}
