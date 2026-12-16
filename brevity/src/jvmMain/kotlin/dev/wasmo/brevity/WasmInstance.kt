@file:OptIn(BrevityInternalApi::class)

package dev.wasmo.brevity

import com.dylibso.chicory.runtime.Instance
import com.dylibso.chicory.runtime.Store
import com.dylibso.chicory.runtime.internal.GcRefStore
import com.dylibso.chicory.wasm.Parser
import com.dylibso.chicory.wasm.WasmModule
import dev.wasmo.brevity.internal.BrevityInternalApi
import dev.wasmo.brevity.internal.HostBridge
import dev.wasmo.brevity.internal.SymbolIndex
import dev.wasmo.brevity.internal.initImports
import java.lang.reflect.Field
import okio.FileSystem
import okio.Path

class WasmInstance private constructor(
  val hostThread: HostThread,
  val store: Store,
  val wasmModule: WasmModule,
  val instance: Instance,
) {
  private val gcRefs: GcRefStore = run {
    val field = Instance::class.java.getDeclaredField("gcRefs")
    field.isAccessible = true
    field.get(instance) as GcRefStore
  }
  private val sweepRequested: Field = GcRefStore::class.java.getDeclaredField("sweepRequested")
    .apply {
      isAccessible = true
    }

  /**
   * There's a bug in Chicory where re-entrant functions are considered to have an empty stack, and
   * that causes the GC to run when it shouldn't. We currently hack around this by manually running
   * the GC. This isn't a good long-term strategy.
   */
  fun gc() {
    sweepRequested.set(gcRefs, true)
    gcRefs.safePoint()
  }

  companion object {
    operator fun invoke(
      hostThread: HostThread,
      fileSystem: FileSystem = FileSystem.SYSTEM,
      path: Path,
      name: String = "name",
      worlds: List<World<*, *>>,
    ): WasmInstance {
      val wasmModule = fileSystem.read(path) {
        Parser.parse(readByteArray())
      }
      return invoke(hostThread, wasmModule, name, worlds)
    }

    operator fun invoke(
      hostThread: HostThread,
      wasmModule: WasmModule,
      name: String = "name",
      worlds: List<World<*, *>>,
    ): WasmInstance {
      hostThread.check()
      val store = Store()
      val symbolIndex = SymbolIndex(wasmModule)

      val bridge = HostBridge(hostThread)
      bridge.initImports(store)
      for (world in worlds) {
        world.initImports(bridge, store)
      }

      val instance = store.instantiate(name, wasmModule)
      bridge.init(symbolIndex, instance)
      for (world in worlds) {
        world.initExports(instance)
      }

      return WasmInstance(
        hostThread = hostThread,
        store = store,
        wasmModule = wasmModule,
        instance = instance,
      )
    }
  }
}
