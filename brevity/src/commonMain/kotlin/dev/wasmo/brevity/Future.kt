@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package dev.wasmo.brevity

expect class Future<T> {
  val sender: Sender<T>
  val receiver: Receiver<T>

  constructor()

  operator fun component1(): Sender<T>
  operator fun component2(): Receiver<T>

  class Sender<T> : Resource {
    suspend fun complete(value: T)

    /**
     * It is an error to drop a sender before calling [complete].
     *
     * @throws ConcurrentModificationException if there is a currently-suspended [complete] on this
     *   sender.
     */
    override fun close()
  }

  class Receiver<T> : Resource {
    suspend fun await(): T

    /**
     * @throws ConcurrentModificationException if there is a currently-suspended [await] on this
     *   receiver.
     */
    override fun close()
  }
}
