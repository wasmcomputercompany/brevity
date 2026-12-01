package dev.wasmo.brevity.interop


import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.notification.RunNotifier
import org.junit.runners.BlockJUnit4ClassRunner
import org.junit.runners.model.FrameworkMethod
import org.junit.runners.model.Statement

/**
 * Runs a class when `@Test` functions return the [BrevityExecutionTester] to execute.
 *
 * By returning the tester this runner can see those testers before a run and bulk build components.
 */
class BrevityTesterRunner(testClass: Class<*>): BlockJUnit4ClassRunner(testClass) {
  /** The runner maintains only one instance for all test functions to share the same workspace. */
  private val test: Any by lazy { super.createTest() }

  private val testers = mutableMapOf<FrameworkMethod, BrevityExecutionTester>()

  /** The potential build failure when doing the bulk build. */
  private var buildFailure: Throwable? = null

  override fun createTest(): Any = test

  /** Ensures that all test methods in this class are runnable using this runner. */
  override fun validateTestMethods(errors: MutableList<Throwable>) {
    for (method in testClass.getAnnotatedMethods(Test::class.java)) {
      val returnsTester = BrevityExecutionTester::class.java.isAssignableFrom(method.returnType)
      if (method.method.parameterCount != 0 || !returnsTester) {
        errors += Exception("${method.name} must take no parameters and return a BrevityExecutionTester.")
      }
    }
  }

  /** Builds the testers of all the selected tests before running the first one. */
  override fun childrenInvoker(notifier: RunNotifier?): Statement {
    val runTests = super.childrenInvoker(notifier)
    return object : Statement() {
      override fun evaluate() {
        try {
          // This is a clever way to get only the children that are actually being run this round.
          val selected = description.children.toSet()
          for (method in children) {
            if (describeChild(method) in selected && !isIgnored(method)) {
              testers[method] = method.invokeExplosively(test) as BrevityExecutionTester
            }
          }
          runBlocking {
            for ([workspace, group] in testers.values.groupBy { it.workspace }) {
              workspace.build(group)
            }
          }
        } catch (e: Throwable) {
          buildFailure = e
        }
        runTests.evaluate()
      }
    }
  }

  /** Execute the tests that were already bulk built if possible */
  override fun methodInvoker(method: FrameworkMethod, test: Any): Statement {
    return object : Statement() {
      override fun evaluate() {
        val tester = testers[method]
        buildFailure?.let { failure ->
          // Only the testers that broke the build report it. The others just name them.
          val blamed = testers.values.filter {
            (failure is StepFailure && failure.owner == it.name)
              || (failure.cause as? CommandFailure)?.blames(it.layout) == true }
          if (blamed.isEmpty() || tester in blamed) throw failure
          throw AssertionError("Not built. The build stopped when ${blamed.joinToString { it.name }} failed.")
        }
        runTest(timeout = 2.minutes) { testers.getValue(method).execute() }
      }
    }
  }
}
