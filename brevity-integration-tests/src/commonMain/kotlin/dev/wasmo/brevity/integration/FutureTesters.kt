package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Future
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.supervisorScope
import wit.wasmo.testing.FutureReceiver
import wit.wasmo.testing.FutureSender

internal class FutureSenderTester(
  private val sender: Future.Sender<String>,
) : FutureSender() {
  private var currentJobs = ArrayDeque<Job>()

  override suspend fun sendOrFail(value_: String) {
    return supervisorScope {
      coroutineScope {
        val job = currentCoroutineContext()[Job]!!
        currentJobs += job
        try {
          sender.complete(value_)
        } finally {
          currentJobs -= job
        }
      }
    }
  }

  override suspend fun cancelSend() {
    currentJobs.first().cancel()
  }

  override fun closeOrFail() {
    sender.close()
  }
}

internal class FutureReceiverTester(
  private val receiver: Future.Receiver<String>,
) : FutureReceiver() {
  private var currentJobs = ArrayDeque<Job>()

  override suspend fun receiveOrFail(): String {
    return supervisorScope {
      coroutineScope {
        val job = coroutineContext[Job]!!
        currentJobs += job
        try {
          receiver.await()
        } finally {
          currentJobs -= job
        }
      }
    }
  }

  override suspend fun cancelReceive() {
    currentJobs.first().cancel()
  }

  override fun closeOrFail() {
    receiver.close()
  }
}

internal suspend fun FutureReceiver.await(): String {
  return coroutineScope {
    receiveOrFail()
  }
}

internal suspend fun FutureSender.complete(value: String) {
  return coroutineScope {
    sendOrFail(value)
  }
}

internal fun FutureReceiver.closeReceiver() = closeOrFail()

internal fun FutureSender.closeSender() = closeOrFail()
