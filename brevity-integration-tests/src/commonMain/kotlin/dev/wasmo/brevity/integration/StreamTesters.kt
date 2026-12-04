package dev.wasmo.brevity.integration

import dev.wasmo.brevity.Result
import dev.wasmo.brevity.Stream
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.supervisorScope
import wit.wasmo.testing.Failure
import wit.wasmo.testing.StreamReceiver
import wit.wasmo.testing.StreamSender

internal class StreamSenderTester(
  private val sender: Stream.Sender<String>,
) : StreamSender() {
  private var currentJobs = ArrayDeque<Job>()

  override fun isReceiverClosed() = sender.receiverClosed

  override suspend fun awaitReceiveOrFail(): Result<*, Failure> {
    try {
      sender.awaitReceive()
      return Result.Ok(Unit)
    } catch (e: Throwable) {
      return e.toResultOrNull<Unit>() ?: throw e
    }
  }

  override suspend fun sendSomeOrFail(values: List<String>): Result<Int, Failure> {
    return supervisorScope {
      coroutineScope {
        val job = currentCoroutineContext()[Job]!!
        currentJobs += job
        try {
          Result.Ok(sender.sendSome(values))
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

internal class StreamReceiverTester(
  private val receiver: Stream.Receiver<String>,
) : StreamReceiver() {
  private var currentJobs = ArrayDeque<Job>()

  override fun isSenderClosed() = receiver.senderClosed

  override suspend fun awaitSendOrFail(): Result<*, Failure> {
    try {
      receiver.awaitSend()
      return Result.Ok(Unit)
    } catch (e: Throwable) {
      return e.toResultOrNull<Unit>() ?: throw e
    }
  }

  override suspend fun receiveOrFail(count: Int): Result<List<String>, Failure> {
    return supervisorScope {
      coroutineScope {
        val job = coroutineContext[Job]!!
        currentJobs += job
        try {
          val received = receiver.receive(count)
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

internal suspend fun StreamReceiver.receive(count: Int): List<String> {
  return coroutineScope {
    receiveOrFail(count).getOrThrow()
  }
}

internal suspend fun StreamSender.sendSome(values: List<String>): Int {
  return coroutineScope {
    sendSomeOrFail(values).getOrThrow()
  }
}

internal fun StreamReceiver.closeReceiver() = closeOrFail().getOrThrow()

internal fun StreamSender.closeSender() = closeOrFail().getOrThrow()

internal suspend fun StreamReceiver.awaitSend() = awaitSendOrFail().getOrThrow()

internal suspend fun StreamSender.awaitReceive() = awaitReceiveOrFail().getOrThrow()
