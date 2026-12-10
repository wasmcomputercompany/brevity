package dev.wasmo.brevity.kotlin.abi

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.UNIT
import dev.wasmo.brevity.kotlin.abi.AbiFunction.Result.PointerParameter
import dev.wasmo.brevity.kotlin.code.CodeBuilder
import dev.wasmo.brevity.kotlin.code.withMemoryAllocator
import dev.wasmo.brevity.kotlin.expressions.CodeBlockExpression
import dev.wasmo.brevity.kotlin.expressions.KtExpression
import dev.wasmo.brevity.kotlin.expressions.KtFunction
import dev.wasmo.brevity.kotlin.generator.FunctionEncoder
import dev.wasmo.brevity.kotlin.generator.Symbols

context(codeBuilder: CodeBuilder)
fun AbiLower(
  resourceId: KtExpression?,
  functionEncoder: FunctionEncoder,
): KtFunction = AbiLower(
  loweredFunction = codeBuilder.platform.createLowered(
    functionEncoder.service,
    functionEncoder.function,
  ),
  resourceId = resourceId,
  functionEncoder = functionEncoder,
)

private class AbiLower(
  private val loweredFunction: KtFunction,
  private val resourceId: KtExpression?,
  private val functionEncoder: FunctionEncoder,
) : KtFunction {
  init {
    check(functionEncoder.function.isResource == (resourceId != null))
  }

  context(codeBuilder: CodeBuilder)
  override fun call(
    receiver: KtExpression?,
    parameters: List<KtExpression>,
  ): KtExpression {
    val abiFunction = functionEncoder.function
    return withMemoryAllocator(
      lowerAllocates = abiFunction.parameters.lowerAllocates
        || abiFunction.result is PointerParameter,
    ) { memoryAllocator ->
      val loweredParameterValues = functionEncoder.lowerParameters(
        parameterValues = buildList {
          if (resourceId != null) add(resourceId)
          addAll(parameters)
        },
        memoryAllocator = memoryAllocator,
      )

      if (functionEncoder.function.isTask) {
        return@withMemoryAllocator callLaunchTask(loweredParameterValues, receiver)
      }

      val loweredResult = loweredFunction.call(receiver, loweredParameterValues)
      if (functionEncoder.function.isSubtask) {
        val taskName = contextOf<CodeBuilder>().newName("task")
        contextOf<CodeBuilder>().addStatement(
          "val %N = %M() as %T",
          taskName,
          Symbols.Brevity.CurrentTask,
          Symbols.Brevity.RootTask,
        )
        contextOf<CodeBuilder>().addStatement(
          "%L.awaitSubtaskComplete(%T(%L.toUInt()))",
          taskName,
          Symbols.Brevity.PackedSubtaskResult,
          loweredResult.code,
        )
      }

      okResultOrThrow(
        functionEncoder.liftReturnValue(loweredResult)
      )
    }
  }

  context(codeBuilder: CodeBuilder)
  private fun okResultOrThrow(loweredResult: CodeBlock): KtExpression {
    val resultValue = functionEncoder.function.result.value
    val exceptionTypeMapper = resultValue?.exceptionTypeMapper

    // If the exception mapper doesn't apply to this type, just return it.
    if (exceptionTypeMapper == null) {
      return CodeBlockExpression(
        type = resultValue?.type ?: UNIT,
        nameHint = "result",
        code = loweredResult,
      )
    }

    // Return on Result.Ok, throw on Result.Error.
    val okResultName = codeBuilder.newName("okResult")
    val resultName = codeBuilder.newName("result")
    codeBuilder.addStatement("val %N = %L", resultName, loweredResult)
    codeBuilder.controlFlow("val %N = when (%N)", okResultName, resultName) {
      codeBuilder.controlFlow("is %T ->", Symbols.Brevity.ResultOk) {
        codeBuilder.addStatement("%L", CodeBlock.of("%N.value", resultName))
      }
      codeBuilder.controlFlow("is %T ->", Symbols.Brevity.ResultError) {
        codeBuilder.addStatement(
          "throw %L",
          exceptionTypeMapper.fromWit(CodeBlock.of("%N.value", resultName)),
        )
      }
    }

    return CodeBlockExpression(
      type = resultValue.type,
      nameHint = "okResult",
      code = CodeBlock.of("%N", okResultName),
    )
  }

  context(codeBuilder: CodeBuilder)
  private fun callLaunchTask(
    loweredParameterValues: List<KtExpression>,
    receiver: KtExpression?,
  ): KtExpression {
    val resultValue = functionEncoder.function.result.value
    val resultName = resultValue?.let {
      codeBuilder.newName("result")
        .also { codeBuilder.add("val %N = ", it) }
    }
    codeBuilder.add(
      "%L.launchTask<%T>(⇥\n",
      codeBuilder.bridge,
      resultValue?.unmappedReturnType ?: UNIT,
    )
    codeBuilder.add("name = %S,\n", functionEncoder.function.kotlinName)
    codeBuilder.add("execute = {⇥\n")
    codeBuilder.nameAllocatorScope {
      val packedAsyncResult = loweredFunction.call(receiver, loweredParameterValues)
      contextOf<CodeBuilder>().addStatement(
        "%T(%L.toUInt())",
        Symbols.Brevity.PackedAsyncResult,
        packedAsyncResult.code,
      )
    }
    codeBuilder.add("⇤},\n")

    val eventName = codeBuilder.newName("event")
    codeBuilder.add("callback = { %N ->⇥\n", eventName)
    codeBuilder.nameAllocatorScope {
      val callback = codeBuilder.platform.createLowered(
        functionEncoder.service,
        functionEncoder.function.asyncExportCallback!!,
      )

      val callbackResult = callback.call(
        receiver = receiver,
        parameters = listOf(
          CodeBlockExpression(
            INT,
            "eventCode",
            CodeBlock.of("%N.code", eventName),
            immediate = true,
          ),
          CodeBlockExpression(INT, "p1", CodeBlock.of("%N.p1", eventName), immediate = true),
          CodeBlockExpression(INT, "p2", CodeBlock.of("%N.p2", eventName), immediate = true),
        ),
      )
      contextOf<CodeBuilder>().addStatement(
        "%T(%L.toUInt())",
        Symbols.Brevity.PackedAsyncResult,
        callbackResult.code,
      )
    }
    codeBuilder.add("⇤},\n")
    codeBuilder.add("⇤)\n")

    if (resultName == null) return KtExpression.Unit

    return okResultOrThrow(CodeBlock.of("%N", resultName))
  }
}
