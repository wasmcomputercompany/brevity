package dev.wasmo.brevity.kotlin.expressions

import dev.wasmo.brevity.kotlin.code.CodeBuilder

interface Computation {
  /**
   * Emits code to perform this computation, and returns an expression holding its result. This may
   * be a regular function call, or an adapted function call like a lift or a lower.
   */
  context(codeBuilder: CodeBuilder)
  operator fun invoke(inputs: List<KtExpression>): KtExpression
}
