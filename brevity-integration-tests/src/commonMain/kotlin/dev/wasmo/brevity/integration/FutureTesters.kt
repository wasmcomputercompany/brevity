package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Future
import dev.wasmo.brevity.Result
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.supervisorScope
import wit.wasmo.testing.Failure
import wit.wasmo.testing.FutureReceiver
import wit.wasmo.testing.FutureSender

internal class FutureSenderTester(
  private val sender: Future.Sender<String>,
) : FutureSender() {
  private var currentJobs = ArrayDeque<Job>()

  override suspend fun sendOrFail(value_: String): Result<*, Failure> {
    return supervisorScope {
      coroutineScope {
        val job = currentCoroutineContext()[Job]!!
        currentJobs += job
        try {
          Result.Ok(sender.complete(value_))
        } catch (e: Throwable) {
          e.toResultOrNull() ?: throw e
        } finally {
          currentJobs -= job
        }
      }
    }
  }

  override suspend fun cancelSend() {
    currentJobs.first().cancel()
  }

  override fun closeOrFail(): Result<*, Failure> {
    try {
      sender.close()
      return Result.Ok(Unit)
    } catch (e: Throwable) {
      return e.toResultOrNull<Unit>() ?: throw e
    }
  }
}

internal class FutureReceiverTester(
  private val receiver: Future.Receiver<String>,
) : FutureReceiver() {
  private var currentJobs = ArrayDeque<Job>()

  override suspend fun receiveOrFail(): Result<String, Failure> {
    return supervisorScope {
      coroutineScope {
        val job = coroutineContext[Job]!!
        currentJobs += job
        try {
          val received = receiver.await()
          Result.Ok(received)
        } catch (e: Throwable) {
          e.toResultOrNull() ?: throw e
        } finally {
          currentJobs -= job
        }
      }
    }
  }

  override suspend fun cancelReceive() {
    currentJobs.first().cancel()
  }

  override fun closeOrFail(): Result<*, Failure> {
    try {
      receiver.close()
      return Result.Ok(Unit)
    } catch (e: Throwable) {
      return e.toResultOrNull<Unit>() ?: throw e
    }
  }
}

internal suspend fun FutureReceiver.await(): String {
  return coroutineScope {
    receiveOrFail().getOrThrow()
  }
}

internal suspend fun FutureSender.complete(value: String) {
  return coroutineScope {
    sendOrFail(value).getOrThrow()
  }
}

internal fun FutureReceiver.closeReceiver() = closeOrFail().getOrThrow()

internal fun FutureSender.closeSender() = closeOrFail().getOrThrow()
