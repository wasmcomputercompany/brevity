package dev.wasmo.brevity.interop


import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runners.BlockJUnit4ClassRunner
import org.junit.runners.model.FrameworkMethod
import org.junit.runners.model.Statement

/**
 * Runs a class when `@Test` functions return the [BrevityExecutionTester] to execute.
 *
 * By returning the tester this runner can see those testers before a run and bulk build components.
 */
class BrevityTesterRunner(testClass: Class<*>): BlockJUnit4ClassRunner(testClass) {
  override fun validateTestMethods(errors: MutableList<Throwable>) {
    for (method in testClass.getAnnotatedMethods(Test::class.java)) {
      val returnsTester = BrevityExecutionTester::class.java.isAssignableFrom(method.returnType)
      if (method.method.parameterCount != 0 || !returnsTester) {
        errors += Exception("${method.name} must take no parameters and return a BrevityExecutionTester.")
      }
    }
  }

  override fun methodInvoker(method: FrameworkMethod, test: Any): Statement {
    return object : Statement() {
      override fun evaluate() {
        val tester = method.invokeExplosively(test) as BrevityExecutionTester
        runTest {
          tester.workspace.build(listOf(tester))
          tester.execute()
        }
      }
    }
  }
}
