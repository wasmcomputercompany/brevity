package dev.wasmo.brevity.kotlin.abi

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.TypeName
import dev.wasmo.brevity.kotlin.code.CodeBuilder
import dev.wasmo.brevity.kotlin.expressions.CodeBlockExpression
import dev.wasmo.brevity.kotlin.expressions.KtExpression
import dev.wasmo.brevity.kotlin.expressions.KtFunction
import dev.wasmo.brevity.kotlin.expressions.makeImmediate
import dev.wasmo.brevity.kotlin.generator.FunctionEncoder
import dev.wasmo.brevity.kotlin.generator.Symbols
import dev.wasmo.brevity.kotlin.generator.TypeMapper

class CallLifted(
  private val functionEncoder: FunctionEncoder,
) : KtFunction {
  context(codeBuilder: CodeBuilder)
  override fun call(
    receiver: KtExpression?,
    parameters: List<KtExpression>,
  ): KtExpression {
    val resultValue = functionEncoder.function.result.value
    val exceptionTypeMapper = resultValue?.exceptionTypeMapper
    return when {
      exceptionTypeMapper != null -> callLiftedCatching(
        codeBuilder = codeBuilder,
        receiver = receiver,
        parameters = parameters,
        resultType = resultValue.type,
        errorType = resultValue.errorType!!,
        exceptionTypeMapper = resultValue.exceptionTypeMapper,
      )

      else -> callLifted(receiver, parameters)
    }
  }

  private fun callLiftedCatching(
    codeBuilder: CodeBuilder,
    receiver: KtExpression?,
    parameters: List<KtExpression>,
    resultType: TypeName,
    errorType: TypeName,
    exceptionTypeMapper: TypeMapper,
  ): KtExpression {
    val resultName = codeBuilder.newName("result")
    context(codeBuilder) {
      val exceptionName = codeBuilder.newName("e")
      codeBuilder.beginControlFlow("val %N = try", resultName)
      val liftedResult = callLifted(receiver, parameters).makeImmediate()
      codeBuilder.add(
        "%T.Ok<%T, %T>(%L)\n",
        Symbols.Brevity.Result,
        resultType,
        errorType,
        liftedResult.code,
      )
      codeBuilder.nextControlFlow(
        "catch (%N: %T)",
        exceptionName,
        exceptionTypeMapper.type,
      )
      codeBuilder.add(
        "%T.Error<%T, %T>(%L)\n",
        Symbols.Brevity.Result,
        resultType,
        errorType,
        exceptionTypeMapper.toWit(CodeBlock.of("%N", exceptionName)),
      )
      codeBuilder.endControlFlow()
    }

    return CodeBlockExpression(
      type = resultType,
      nameHint = "result",
      code = CodeBlock.of("%N", resultName),
      immediate = true,
    )
  }

  context(codeBuilder: CodeBuilder)
  fun callLifted(
    receiver: KtExpression?,
    parameters: List<KtExpression>,
  ): KtExpression {
    check(receiver == null)

    val abiFunction = functionEncoder.function
    val resultValue = abiFunction.result.value
    val resultName = when {
      resultValue != null -> codeBuilder.newName("result")
      else -> null
    }

    check(parameters.size == abiFunction.parameters.parameters.size)
    val p = abiFunction.parameters.parameters.zip(parameters).iterator()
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

    if (resultName == null || resultValue == null) return KtExpression.Unit

    return CodeBlockExpression(
      type = resultValue.type,
      nameHint = "result",
      code = CodeBlock.of("%N", resultName),
      immediate = true,
    )
  }
}
