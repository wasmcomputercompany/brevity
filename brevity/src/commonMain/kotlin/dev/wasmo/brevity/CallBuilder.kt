package dev.wasmo.brevity

import dev.wasmo.brevity.internal.BrevityInternalApi

/** This is used internally by Brevity to implement flattening. */
@BrevityInternalApi
class CallBuilder(
  valueCount: Int,
) {
  private var next = 0
  private val values = LongArray(valueCount)

  fun put(v: Int) {
    put(v.toLong())
  }

  fun put(v: Long) {
    values[next++] = v
  }

  fun put(v: Float) {
    put(v.toBits())
  }

  fun put(v: Double) {
    put(v.toBits())
  }

  fun skip(count: Int) {
    next += count
  }

  fun takeI32() = takeI64().toInt()
  fun takeI64() = values[next++ - values.size]
  fun takeF32() = Float.fromBits(takeI32())
  fun takeF64() = Double.fromBits(takeI64())
}
