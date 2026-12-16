Concurrency
===========

Brevity doesn't require or support a concurrent Wasm engine.

Each `WasmInstance` is confined to a `HostThread`, which attempts limited enforcement to prevent
multiple JVM threads from interacting with it.

To call Brevity from another JVM thread, use `withContext()`:

```kotlin
withContext(hostThread.dispatcher) {
  // Safe to call guest functions.
  world.guest.hello()
}
```
