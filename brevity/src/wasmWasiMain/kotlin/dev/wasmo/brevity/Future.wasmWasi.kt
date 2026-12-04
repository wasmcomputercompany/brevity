@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
@file:OptIn(BrevityInternalApi::class)

package dev.wasmo.brevity

import dev.wasmo.brevity.internal.BrevityInternalApi
import dev.wasmo.brevity.internal.StreamBinding

actual class Future<T> actual constructor() {
  actual val sender = Sender(this)
  actual val receiver = Receiver(this)

  actual operator fun component1(): Sender<T> = sender
  actual operator fun component2(): Receiver<T> = receiver

  actual class Sender<T> : Resource {
    internal constructor(future: Future<T>)

    actual suspend fun complete(value: T) {
      TODO()
    }
  }

  actual class Receiver<T> : Resource {
    internal constructor(future: Future<T>)

    @BrevityInternalApi
    fun initBinding(streamBinding: StreamBinding<T>) {
    }

    actual suspend fun await(): T {
      TODO()
    }
  }
}
