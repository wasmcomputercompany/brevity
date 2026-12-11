Rust
====

Brevity uses Rust as a reference implementation of WIT and WebAssembly.

Rust
----

The Rust folks recommend installing via [rustup] and not homebrew.

Install Brevity’s required Rust release, targets, and tools:

```bash
$ rustup install 1.100.1
$ rustup override set 1.100.1-aarch64-apple-darwin
$ rustup target add wasm32-wasip3
$ cargo install \
    cargo-expand \
    wasm-tools \
    wasmtime-cli \
    wkg
```

Cargo Expand
============

Debug Rust with `cargo-expand`.

```bash
$ cargo expand
```

wasm-tools
==========

We use [wasm-tools] to process generated `.wasm` files.

wasmtime
========

We use [wasmtime] to execute Brevity's WebAssembly tests.

wkg
===

We use [wkg] to fetch and publish `.wit` files.

[rustup]: https://rust-lang.org/tools/install/
[wasm-tools]: https://github.com/bytecodealliance/wasm-tools/
[wasmtime]: https://github.com/bytecodealliance/wasmtime/
[wkg]: https://github.com/bytecodealliance/wasm-pkg-tools/
