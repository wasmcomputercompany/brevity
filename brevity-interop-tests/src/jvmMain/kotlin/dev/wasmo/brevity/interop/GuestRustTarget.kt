package dev.wasmo.brevity.interop

import dev.wasmo.brevity.Orientation.Export
import dev.wasmo.brevity.Orientation.Import
import dev.wasmo.brevity.kotlin.generator.lowerSnakeCase
import dev.wasmo.brevity.kotlin.generator.upperCamelCase
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

class GuestRustTarget(
  private val name: String,
  private val fileSystem: FileSystem,
  private val layout: ProjectLayout,
  private val testFunctions: List<TestFunction>,
) {
  private val wasiClocksWit: Path =
    "../wasi/brevity-wasi-p3/build/brevity/oci-wit/wasi_clocks@0.3.0/package.wit".toPath()
      .relativeTo(layout.rust)

  suspend fun generate() {
    withContext(Dispatchers.IO + CoroutineName("GuestRustTarget")) {
      val path = layout.rustSrc / "${name}_lib.rs"
      fileSystem.createDirectories(layout.rustSrc)
      fileSystem.write(path) { writeRust() }
    }
  }

  private fun BufferedSink.writeRust() {
    writeUtf8(
      """
      |#![allow(unused_imports)]
      |
      """.trimMargin(),
    )
    if (testFunctions.any { it.futures }) {
      writeUtf8(
        """
        |use crate::bindings::wit_future::FuturePayload;
        |use wit_bindgen::FutureReader;
        |extern crate futures;
        |
        """.trimMargin(),
      )
    }
    writeUtf8(
      """
      |use std::thread::sleep;
      |use std::time::Duration;
      |
      |
      """.trimMargin(),
    )
    writeUtf8(
      """
      |mod bindings {
      |    wit_bindgen::generate!({
      |        path: [
      |          "$wasiClocksWit",
      |          "wit/bridge-type-$name-test.wit",
      |        ],
      |        with: {
      |          "wasi:clocks/types@0.3.0": generate,
      |          "wasi:clocks/monotonic-clock@0.3.0": generate,
      |        },
      |        additional_derives: [PartialEq],
      |        world: "brevity:testing/test-world"
      |    });
      |
      |    use super::BrevityTesting;
      |    export!(BrevityTesting);
      |}
      |
      |struct BrevityTesting;
      |
      |
      """.trimMargin(),
    )

    val parentToTestFunctions = testFunctions.groupBy { it.functionParent }
    for ((parent, childFunctions) in parentToTestFunctions) {
      val serviceName = parent.serviceName.lowerSnakeCase
      when (parent) {
        FunctionParent.WorldExport -> {
          writeUtf8(
            """
            |impl bindings::Guest for BrevityTesting {
            |
            """.trimMargin(),
          )
          for (memberServiceFunctions in parentToTestFunctions.values) {
            for (testFunction in memberServiceFunctions.filter { it.orientation == Import }) {
              with(testFunction) {
                rustDeclareTrampoline()
              }
            }
          }
        }

        FunctionParent.InterfaceExport -> {
          writeUtf8(
            """
            |impl bindings::exports::brevity::testing::$serviceName::Guest for BrevityTesting {
            |
            """.trimMargin(),
          )
        }

        FunctionParent.ResourceExport -> {
          val resourceName = parent.identifier.upperCamelCase
          writeUtf8(
            """
            |struct Real$resourceName {
            |}
            |
            |impl bindings::exports::brevity::testing::$serviceName::Guest for BrevityTesting {
            |    type $resourceName = Real$resourceName;
            |
            |    fn create() -> bindings::exports::brevity::testing::$serviceName::$resourceName {
            |        bindings::exports::brevity::testing::$serviceName::$resourceName::new(Real$resourceName {})
            |    }
            |}
            |
            |impl bindings::exports::brevity::testing::$serviceName::Guest$resourceName for Real$resourceName {
            |
            """.trimMargin(),
          )
        }

        else -> continue
      }

      for (testFunction in childFunctions.filter { it.orientation == Export }) {
        with(testFunction) {
          rustDeclare()
        }
      }

      writeUtf8(
        """
        |}
        |
        |
        """.trimMargin(),
      )
    }
    writeUtf8(
      """
      |// We don't have a Rust async sleep function, so call the WASIp3 one directly.
      |async fn sleep_millis(delay_millis: u64) {
      |  bindings::wasi::clocks::monotonic_clock::wait_for(delay_millis * 1_000_000).await;
      |}
      |
      """.trimMargin(),
    )
  }
}
