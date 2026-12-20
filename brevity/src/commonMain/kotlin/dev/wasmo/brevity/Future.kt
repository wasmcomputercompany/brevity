@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package dev.wasmo.brevity

/**
 * A WIT `future<T>`.
 *
 * ### Passing Futures
 *
 * When a `future` is a parameter or return type in a WIT declaration, it is always the
 * [Receiver] that is passed. There is no mechanism to pass the [Sender] of a future.
 *
 * ### Concurrency
 *
 * [Sender.complete] and [Receiver.await] calls may overlap each other. Typically, Wasm performs one
 * operation and the host performs the other. In this case, both host must be on the Wasm instance's
 * `HostThread`.
 *
 * If both operations are performed by the host, the sender and receiver may be on different host
 * threads.
 *
 * ### Resource Leaks
 *
 * A future may be used to safely transmit ownership of a resource that must be managed. If the
 * [Sender.complete] function returns normally, the value was successfully transmitted from sender
 * to receiver. Otherwise, the value is not sent, and it is the responsibility of the sender to
 * close any resources it holds.
 */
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
