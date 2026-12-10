package dev.wasmo.brevity.kotlin.abi

import com.squareup.kotlinpoet.CodeBlock
import dev.wasmo.brevity.kotlin.code.CodeBuilder
import dev.wasmo.brevity.kotlin.expressions.Expression
import dev.wasmo.brevity.kotlin.expressions.Computation
import dev.wasmo.brevity.kotlin.expressions.makeImmediate
import dev.wasmo.brevity.kotlin.generator.FunctionEncoder
import dev.wasmo.brevity.kotlin.generator.Symbols

class CallLifted(
  private val functionEncoder: FunctionEncoder,
) : Computation {
  context(codeBuilder: CodeBuilder)
  override fun invoke(inputs: List<Expression>): Expression {
    return when (val resultValue = functionEncoder.function.result.value) {
      is AbiFunction.ResultValue.MappedException -> callLiftedCatching(
        inputs = inputs,
        resultValue = resultValue,
      )

      is AbiFunction.ResultValue.Identity, null -> callLifted(inputs)
    }
  }

  context(codeBuilder: CodeBuilder)
  private fun callLiftedCatching(
    inputs: List<Expression>,
    resultValue: AbiFunction.ResultValue.MappedException,
  ): Expression {
    val resultName = codeBuilder.newName("result")
    val exceptionName = codeBuilder.newName("e")
    codeBuilder.beginControlFlow("val %N = try", resultName)
    val liftedResult = callLifted(inputs).makeImmediate()
    codeBuilder.add(
      "%T.Ok<%T, %T>(%L)\n",
      Symbols.Brevity.Result,
      resultValue.type,
      resultValue.errorType,
      liftedResult.code,
    )
    codeBuilder.nextControlFlow(
      "catch (%N: %T)",
      exceptionName,
      resultValue.exceptionTypeMapper.type,
    )
    codeBuilder.add(
      "%T.Error<%T, %T>(%L)\n",
      Symbols.Brevity.Result,
      resultValue.type,
      resultValue.errorType,
      resultValue.exceptionTypeMapper.toWit(CodeBlock.of("%N", exceptionName)),
    )
    codeBuilder.endControlFlow()

    return Expression.named(resultValue.type, resultName)
  }

  context(codeBuilder: CodeBuilder)
  fun callLifted(inputs: List<Expression>): Expression {
    val abiFunction = functionEncoder.function
    val resultValue = abiFunction.result.value
    val resultName = when {
      resultValue != null -> codeBuilder.newName("result")
      else -> null
    }

    check(inputs.size == abiFunction.parameters.parameters.size)
    val p = abiFunction.parameters.parameters.zip(inputs).iterator()
    val receiver = functionEncoder.liftReceiver(p).makeImmediate()
    if (resultName != null) {
      codeBuilder.add("val %N = ", resultName)
    }
    codeBuilder.add(
      "%L.%N(⇥",
      receiver.code,
      abiFunction.kotlinName,
    )

    if (p.hasNext()) {
      codeBuilder.add("\n")
    }
    while (p.hasNext()) {
      val [spec, value] = p.next()
      codeBuilder.add(
        "%N = %L,\n",
        spec.name,
        value.code,
      )
    }
    codeBuilder.add("⇤)\n")

    if (resultName == null || resultValue == null) return Expression.Unit

    return Expression.named(resultValue.type, resultName)
  }
}
