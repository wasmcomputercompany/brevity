@file:OptIn(UnsafeWasmMemoryApi::class, ExperimentalWasmInterop::class)

package dev.wasmo.brevity.internal

import kotlin.wasm.unsafe.Pointer
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi

/** Read a list of values from linear memory. */
@BrevityInternalApi
internal interface Loader<T> {
  fun load(
    binding: StreamBinding<T>,
    address: Pointer,
    count: Int,
  )

  class ValueLoader<T> : Loader<T> {
    var value: T? = null

    override fun load(
      binding: StreamBinding<T>,
      address: Pointer,
      count: Int,
    ) {
      value = binding.load(address)
    }
  }

  class ListLoader<T> : Loader<T> {
    var list: List<T> = listOf()
      private set

    override fun load(
      binding: StreamBinding<T>,
      address: Pointer,
      count: Int,
    ) {
      val byteCount = binding.byteCount
      list = List(count) { index ->
        binding.load(address + (byteCount * index))
      }
    }
  }

  class UByteArrayLoader(
    private val array: UByteArray,
    private val offset: Int,
  ) : Loader<UByte> {
    override fun load(
      binding: StreamBinding<UByte>,
      address: Pointer,
      count: Int,
    ) {
      address.loadByteArray(array.asByteArray(), offset, offset + count)
    }
  }

  object UnitLoader : Loader<Unit> {
    override fun load(
      binding: StreamBinding<Unit>,
      address: Pointer,
      count: Int,
    ) {
    }
  }
}
