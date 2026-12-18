package dev.wasmo.brevity

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * The JVM thread that a [WasmInstance] is confined to. It is an error to interact with the host or
 * guest interfaces from a different thread.
 */
interface HostThread : AutoCloseable {
  val dispatcher: CoroutineDispatcher

  fun check()
}

class ExecutorHostThread private constructor(
  private val name: String,
  keepAliveDuration: Duration,
) : HostThread, ThreadFactory {
  private var onlyWasmThread: Thread? = null

  override val dispatcher: CoroutineDispatcher = run {
    val executor = ThreadPoolExecutor(
      0, // corePoolSize
      1, // maximumPoolSize
      keepAliveDuration.inWholeMilliseconds, // keepAliveTime
      TimeUnit.MILLISECONDS, // unit
      LinkedBlockingQueue(), // workQueue
      this, // threadFactory
    )
    executor.asCoroutineDispatcher()
  }

  override fun check() {
    val currentThread = Thread.currentThread()
    check(currentThread == onlyWasmThread) {
      "expected to be executing on $onlyWasmThread but was $currentThread"
    }
  }

  override fun newThread(runnable: Runnable): Thread {
    return thread(
      start = false,
      name = name,
    ) {
      check(onlyWasmThread == null)
      onlyWasmThread = Thread.currentThread()
      try {
        runnable.run()
      } finally {
        onlyWasmThread = null
      }
    }
  }

  override fun close() {
    // TODO: shutdown, but not violently
  }

  override fun toString() = name

  companion object {
    /**
     * Returns a new host thread that has its own exclusively-owned JVM thread.
     */
    operator fun invoke(
      name: String,
      keepAliveDuration: Duration = 60.seconds,
    ) = ExecutorHostThread(name, keepAliveDuration)
  }
}
