Change Log
==========

## Version 0.11.0

_2026-12-20_

 * Fix: Don't generate invalid code when an exported resource is in a different package than the
   world that uses it.


## Version 0.10.0

_2026-12-19_

 * New: Support parallelism on `Stream` and `Future` when both sender and receiver are on the host
   JVM. If either end is on Wasm, then both ends must be on the `HostThread`. Otherwise, the two
   ends can be on any pair of threads.


## Version 0.9.0

_2026-12-18_

 * New: `HostThread` API for moving Wasm calls to the correct thread on the host JVM. Each
   `WasmInstance` may only be used from a single thread, but previously there were no APIs to manage
   that constraint.


## Version 0.8.0

_2026-12-11_

 * New: implement exception mapping. This new feature maps return values of type `result` to
   exceptions. Opt-in by configuring which error types are mapped to exceptions.
 * New: implement `static` functions and constructors on resources. Both generate declarations on
   the resource’s enclosing interface or world.


## Version 0.7.1

_2026-12-08_

 * Fix: fully-qualify the world name in generated code. We saw invalid code when interfaces were in
   a different package from their enclosing world.


## Version 0.7.0

_2026-12-08_

 * New: `currentTask()` returns the coroutine context’s task, necessary to launch new
   coroutines.
 * New: `Future` and `Stream` class implementations. Our stream implementation has fast
   paths for byte arrays and unit values.
 * Breaking: Rename artifact repository tasks to `wkgGet`, `wkgFetch`, and `wkgPublish`.
 * Fix: Don't crash when multiple variants use incompatible flattened types.
 * Upgrade: [Kotlin 2.5.0].
 * Upgrade: [Rust 1.100.1].


## Version 0.6.0

_2026-11-01_

 * New: Implement interface and resource functions.
 * New: Implement import calls.
 * New: Implement async calls.
 * New: Implement the `map` type.
 * New: Honor `__init_stack_pointer` and `__init_tls_base` globals.
 * Fix: Fail when keywords are used as identifiers.
 * Fix: Correctly implement alignment when encoding types.


## Version 0.5.0

_2026-10-06_

 * Fix: Allocate memory consistently when lifting and lowering parameters.
 * New: Publish `.wit` files to a registry.


## Version 0.4.0

_2026-09-16_

 * New: Support type aliases and flags.
 * Breaking: Change APIs to configure the Brevity Gradle plugin.
 * New: Support downloading `.wit` files from an OCI registry. This requires [wkg] on the host
   computer's `$PATH`.
 * New: `WitAdapter` enables mapping WIT-generated types to Kotlin types.


## Version 0.3.0

_2026-09-02_

 * New: Promote type declarations inside of `types` interfaces to the top-level.
 * Fix: Better detection and reporting of malformed identifiers.
 * Fix: Ignore preceding `%` signs on identifiers.
 * Fix: Don't put underscores in package names.


## Version 0.2.0

_2026-08-28_

 * Fix: Support passing allocated parameters from host to guest.
 * Breaking: Change how WASI packages are organized.
 * Breaking: Use ByteString as the encoded byte for `list<s8>` and `list<u8>`.
 * New: Better context on issues reported in `.wit` files.
 * Fix: Retain `@WasmoExport`-annotated functions, when they are not in the application module.


## Version 0.1.1

_2026-08-26_

 * Fix: Depend on the published artifact when running the Brevity Gradle plugin.


## Version 0.1.0

_2026-08-26_

Initial release.


[wkg]: https://github.com/bytecodealliance/wasm-pkg-tools
[Rust 1.100.1]: https://blog.rust-lang.org/2026/11/27/Rust-1.100.1/
[Kotlin 2.5.0]: https://github.com/JetBrains/kotlin/releases/tag/v2.5.0
