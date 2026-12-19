package dev.wasmo.brevity.internal

import java.util.concurrent.Semaphore
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@OptIn(ExperimentalContracts::class)
internal inline fun <T> Semaphore.withLock(block: () -> T): T {
  contract {
    callsInPlace(block, InvocationKind.EXACTLY_ONCE)
  }
  acquire()
  try {
    return block()
  } finally {
    release()
  }
}

@OptIn(ExperimentalContracts::class)
internal inline fun <T> Semaphore.withUncontendedLock(block: () -> T): T {
  contract {
    callsInPlace(block, InvocationKind.EXACTLY_ONCE)
  }
  check(tryAcquire()) { "unexpected lock contention" }
  try {
    return block()
  } finally {
    release()
  }
}
