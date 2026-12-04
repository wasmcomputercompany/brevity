@file:OptIn(
  UnsafeWasmMemoryApi::class,
  ExperimentalWasmInterop::class,
)

package dev.wasmo.brevity.internal

import kotlin.wasm.unsafe.MemoryAllocator
import kotlin.wasm.unsafe.Pointer
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi

/** Write a list of values into linear memory. */
@BrevityInternalApi
internal interface Storer<T> {
  fun store(
    binding: StreamBinding<T>,
    memoryAllocator: MemoryAllocator,
    address: Pointer,
  )

  class ValueStorer<T>(
    private val value: T,
  ) : Storer<T> {
    override fun store(
      binding: StreamBinding<T>,
      memoryAllocator: MemoryAllocator,
      address: Pointer,
    ) {
      binding.store(memoryAllocator, address, value)
    }
  }

  class ListStorer<T>(
    private val list: List<T>,
  ) : Storer<T> {
    override fun store(
      binding: StreamBinding<T>,
      memoryAllocator: MemoryAllocator,
      address: Pointer,
    ) {
      val byteCount = binding.byteCount
      for ((i, element) in list.withIndex()) {
        binding.store(memoryAllocator, address + i * byteCount, element)
      }
    }
  }

  class UByteArrayStorer<T>(
    private val array: UByteArray,
    private val offset: Int,
    private val count: Int,
  ) : Storer<T> {
    override fun store(
      binding: StreamBinding<T>,
      memoryAllocator: MemoryAllocator,
      address: Pointer,
    ) {
      address.storeByteArray(array.asByteArray(), offset, offset + count)
    }
  }

  object UnitStorer : Storer<Unit> {
    override fun store(
      binding: StreamBinding<Unit>,
      memoryAllocator: MemoryAllocator,
      address: Pointer,
    ) {
    }
  }
}
