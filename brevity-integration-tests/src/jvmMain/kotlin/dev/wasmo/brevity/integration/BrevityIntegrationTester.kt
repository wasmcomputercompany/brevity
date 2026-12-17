package dev.wasmo.brevity.integration

import dev.wasmo.brevity.HostThread
import dev.wasmo.brevity.WasmInstance
import dev.wasmo.brevity.testing.TestHostThread
import dev.wasmo.brevity.wasi.p1.wasiP1World
import dev.wasmo.brevity.wasi.p2.RealWasiP2Host
import dev.wasmo.brevity.wasi.p2.wasiP2World
import dev.wasmo.brevity.wasi.p3.RealWasiP3Host
import dev.wasmo.brevity.wasi.p3.wasiP3World
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestScope
import okio.Path.Companion.toPath
import wit.wasi.cli.v0_2_0.Imports as WasiP2Imports
import wit.wasi.cli.v0_3_0.Imports as WasiP3Imports
import wit.wasmo.testing.WasmoTesting
import wit.wasmo.testing.World

class BrevityIntegrationTester private constructor(
  hostThread: HostThread,
  wasiP2HostFactory: (WasiP2Imports.Guest) -> WasiP2Imports.Host,
  wasiP3HostFactory: (WasiP3Imports.Guest) -> WasiP3Imports.Host,
) {
  private val kotlinWasmPath =
    "build/compileSync/wasmWasi/main/developmentExecutable/kotlin/brevity-root-brevity-integration-tests.wasm".toPath()

  val host = RealWasmoTestingHost()

  val world = WasmoTesting.World { host }
  val wasiP1 = FakeWasi()

  val wasmInstance = WasmInstance(
    hostThread = hostThread,
    path = kotlinWasmPath,
    worlds = listOf(
      wasiP1World { wasiP1 },
      wasiP2World(wasiP2HostFactory),
      wasiP3World(wasiP3HostFactory),
      world,
    ),
  ).apply {
    // GC after setting everything up, until our GC correctness issue is fixed.
    gc()
  }

  companion object {
    context(scope: TestScope)
    operator fun invoke(
      hostThread: HostThread = TestHostThread(),
      ioDispatcher: CoroutineContext = Dispatchers.IO,
      wasiP2HostFactory: (WasiP2Imports.Guest) -> WasiP2Imports.Host = {
        RealWasiP2Host()
      },
      wasiP3HostFactory: (WasiP3Imports.Guest) -> WasiP3Imports.Host = {
        RealWasiP3Host(scope, ioDispatcher)
      },
    ) = BrevityIntegrationTester(
      hostThread = hostThread,
      wasiP2HostFactory = wasiP2HostFactory,
      wasiP3HostFactory = wasiP3HostFactory,
    )
  }
}
