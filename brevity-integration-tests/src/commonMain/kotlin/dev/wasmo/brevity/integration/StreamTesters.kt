package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Stream
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.supervisorScope
import wit.wasmo.testing.StreamReceiver
import wit.wasmo.testing.StreamSender

internal class StreamSenderTester(
  private val sender: Stream.Sender<String>,
) : StreamSender() {
  private var currentJobs = ArrayDeque<Job>()

  override fun isReceiverClosed() = sender.receiverClosed

  override suspend fun awaitReceiveOrFail() {
    sender.awaitReceive()
  }

  override suspend fun sendSomeOrFail(values: List<String>): Int {
    return supervisorScope {
      coroutineScope {
        val job = currentCoroutineContext()[Job]!!
        currentJobs += job
        try {
          sender.sendSome(values)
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

internal class StreamReceiverTester(
  private val receiver: Stream.Receiver<String>,
) : StreamReceiver() {
  private var currentJobs = ArrayDeque<Job>()

  override fun isSenderClosed() = receiver.senderClosed

  override suspend fun awaitSendOrFail() {
    receiver.awaitSend()
  }

  override suspend fun receiveOrFail(count: Int): List<String> {
    return supervisorScope {
      coroutineScope {
        val job = coroutineContext[Job]!!
        currentJobs += job
        try {
          receiver.receive(count)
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

internal suspend fun StreamReceiver.receive(count: Int): List<String> {
  return coroutineScope {
    receiveOrFail(count)
  }
}

internal suspend fun StreamSender.sendSome(values: List<String>): Int {
  return coroutineScope {
    sendSomeOrFail(values)
  }
}

internal fun StreamReceiver.closeReceiver() = closeOrFail()

internal fun StreamSender.closeSender() = closeOrFail()

internal suspend fun StreamReceiver.awaitSend() = awaitSendOrFail()

internal suspend fun StreamSender.awaitReceive() = awaitReceiveOrFail()
