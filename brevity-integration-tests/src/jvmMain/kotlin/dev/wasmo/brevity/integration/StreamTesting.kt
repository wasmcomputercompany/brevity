package dev.wasmo.brevity.integration

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope

suspend fun TestScope.delayUntil(time: Duration) {
  delay(time - testScheduler.currentTime.milliseconds)
}

suspend fun awaitAll(vararg deferreds: Deferred<*>) {
  for (deferred in deferreds) {
    deferred.await()
  }
}
