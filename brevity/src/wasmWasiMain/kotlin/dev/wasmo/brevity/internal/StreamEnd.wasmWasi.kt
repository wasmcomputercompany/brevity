@file:OptIn(
  ExperimentalCoroutinesApi::class,
  ExperimentalWasmInterop::class,
  UnsafeWasmMemoryApi::class,
)

package dev.wasmo.brevity.internal

import dev.wasmo.brevity.Resource
import dev.wasmo.brevity.currentTask
import kotlin.coroutines.cancellation.CancellationException
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi
import kotlin.wasm.unsafe.withScopedMemoryAllocator
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi

@BrevityInternalApi
internal class StreamEnd<T>(
  private val deferredBinding: Deferred<StreamBinding<T>>,
  private val resource: Resource,
  private val streamEndId: StreamEndId,
) {
  private var closed = false
  var peerClosed = false
    private set

  fun initRep(rep: Int) {
    GuestBridge.putImportedResource(rep, resource)
    resource.rep = rep
    resource.hasRep = true
  }

  internal suspend fun write(
    count: Int,
    storer: Storer<T>,
    rendezvous: Boolean = false,
  ): Int {
    check(!closed) { "closed" }
    val binding = deferredBinding.await()

    if (count == 0 && !rendezvous) return 0

    val byteCount = binding.byteCount
    withScopedMemoryAllocator { memoryAllocator ->
      val address = memoryAllocator.allocate(count * byteCount)
      storer.store(binding, memoryAllocator, address)

      val writeResultInt = when (streamEndId) {
        StreamEndId.StreamWrite -> binding.write(resource.rep, address.address.toInt(), count)
        StreamEndId.FutureWrite -> binding.write(resource.rep, address.address.toInt())
        else -> error("unexpected call")
      }
      var writeResult = PackedCopyResult(writeResultInt.toUInt())

      if (writeResult == PackedCopyResult.Blocked) {
        val task = currentTask() as RootTask
        writeResult = task.awaitStreamProgress(StreamEndId.StreamWrite, binding, resource.rep)
      }

      return when (writeResult.copyResult) {
        CopyResult.Completed -> {
          when (streamEndId) {
            StreamEndId.StreamWrite -> writeResult.progress
            StreamEndId.FutureWrite -> 1
          }
        }

        CopyResult.Cancelled -> {
          // TODO: this leaks elements writeResult.progress until count.
          throw CancellationException()
        }

        CopyResult.Dropped -> {
          peerClosed = true
          when (streamEndId) {
            StreamEndId.StreamWrite -> writeResult.progress
            StreamEndId.FutureWrite -> 0
          }
        }
      }
    }
  }

  internal suspend fun read(
    count: Int,
    loader: Loader<T>,
    rendezvous: Boolean = false,
  ): Int {
    check(!closed) { "closed" }
    val binding = deferredBinding.await()

    if (count == 0 && !rendezvous) return 0

    val byteCount = binding.byteCount
    withScopedMemoryAllocator { memoryAllocator ->
      val address = memoryAllocator.allocate(count * byteCount)

      val readResultInt = when (streamEndId) {
        StreamEndId.StreamRead -> binding.read(resource.rep, address.address.toInt(), count)
        StreamEndId.FutureRead -> binding.read(resource.rep, address.address.toInt())
        else -> error("unexpected call")
      }
      var readResult = PackedCopyResult(readResultInt.toUInt())

      if (readResult == PackedCopyResult.Blocked) {
        val task = currentTask() as RootTask
        readResult = task.awaitStreamProgress(StreamEndId.StreamRead, binding, resource.rep)
      }

      val elementCount = when (readResult.copyResult) {
        CopyResult.Completed -> {
          when (streamEndId) {
            StreamEndId.StreamRead -> readResult.progress
            else -> 1
          }
        }

        CopyResult.Cancelled -> {
          // TODO: this leaks elements 0 until readResult.progress.
          throw CancellationException()
        }

        CopyResult.Dropped -> {
          peerClosed = true
          when (streamEndId) {
            StreamEndId.StreamRead -> readResult.progress
            else -> 0
          }
        }
      }

      if (elementCount > 0) {
        loader.load(binding, address, elementCount)
      }

      return elementCount
    }
  }

  fun close() {
    if (closed) return
    closed = true

    deferredBinding.run {
      invokeOnCompletion {
        if (getCompletionExceptionOrNull() != null) return@invokeOnCompletion

        when (streamEndId) {
          StreamEndId.FutureRead, StreamEndId.StreamRead -> getCompleted().dropRead(resource.rep)
          StreamEndId.FutureWrite, StreamEndId.StreamWrite -> getCompleted().dropWrite(resource.rep)
        }
      }
    }
  }
}
