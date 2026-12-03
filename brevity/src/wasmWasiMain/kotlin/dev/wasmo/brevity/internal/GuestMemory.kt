@file:OptIn(
  ExperimentalWasmInterop::class, ComponentModelInternalApi::class,
  UnsafeWasmMemoryApi::class,
)

package dev.wasmo.brevity.internal

import kotlin.wasm.unsafe.ComponentModelInternalApi
import kotlin.wasm.unsafe.Pointer
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi

@BrevityInternalApi
fun Pointer.loadPointer(): Pointer {
  return Pointer(loadInt().toUInt())
}

@BrevityInternalApi
fun Pointer.loadString(byteCount: Int): String {
  return loadByteArray(byteCount).decodeToString()
}

@BrevityInternalApi
fun Pointer.loadByteArray(byteCount: Int): ByteArray {
  val result = ByteArray(byteCount)
  for (i in 0 until byteCount) {
    result[i] = (this + i).loadByte()
  }
  return result
}

@BrevityInternalApi
fun Pointer.storeString(value: String) {
  val byteArray = value.encodeToByteArray()
  storeByteArray(byteArray)
}

@BrevityInternalApi
fun Pointer.loadByteArray(
  sink: ByteArray,
  startIndex: Int = 0,
  endIndex: Int = sink.size,
) {
  val p0 = this - startIndex
  for (i in startIndex until endIndex) {
    sink[i] = (p0 + i).loadByte()
  }
}

@BrevityInternalApi
fun Pointer.storeByteArray(
  source: ByteArray,
  startIndex: Int = 0,
  endIndex: Int = source.size,
) {
  val p0 = this - startIndex
  for (i in startIndex until endIndex) {
    (p0 + i).storeByte(source[i])
  }
}
