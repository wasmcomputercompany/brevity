package dev.wasmo.brevity.testing

import dev.wasmo.brevity.HostThread
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope

class TestHostThread private constructor(
  override val dispatcher: TestDispatcher,
  private val onlyWasmThread: Thread,
) : HostThread {
  override fun check() {
    val currentThread = Thread.currentThread()
    check(currentThread == onlyWasmThread) {
      "expected to be executing on $onlyWasmThread but was $currentThread"
    }
  }

  override fun close() {
    // TODO: shutdown, but not violently
  }

  override fun toString() = "TestHostThread"

  companion object {
    context(scope: TestScope)
    operator fun invoke() = TestHostThread(
      dispatcher = StandardTestDispatcher(scope.testScheduler),
      onlyWasmThread = Thread.currentThread(),
    )
  }
}
