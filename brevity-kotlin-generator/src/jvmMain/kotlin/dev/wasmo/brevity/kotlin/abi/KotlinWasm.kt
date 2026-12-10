package dev.wasmo.brevity.kotlin.abi

import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.MemberName
import dev.wasmo.brevity.kotlin.code.CodeBuilder
import dev.wasmo.brevity.kotlin.expressions.KtExpression
import dev.wasmo.brevity.kotlin.expressions.Computation
import dev.wasmo.brevity.kotlin.generator.importFunctionName

class WasmImportFunction(
  private val abiService: AbiService,
  private val abiFunction: AbiFunction,
) : Computation {
  context(codeBuilder: CodeBuilder)
  override fun invoke(inputs: List<KtExpression>): KtExpression {
    check(inputs.size == abiFunction.loweredParameterTypes.size)

    val resultValue = abiFunction.result.value
    val [resultName, resultType] = when {
      abiFunction.isSubtask -> codeBuilder.newName("packedSubtaskResult") to INT
      abiFunction.result is AbiFunction.Result.PointerParameter -> null to null
      resultValue != null -> codeBuilder.newName("result") to resultValue.type
      else -> null to null
    }

    if (resultName != null) {
      codeBuilder.add("val %N = ", resultName)
    }

    codeBuilder.add(
      "%M(⇥",
      MemberName(abiService.apiClassName.packageName, abiFunction.name.importFunctionName),
    )
    if (inputs.isNotEmpty()) {
      codeBuilder.add("\n")
    }
    for (input in inputs) {
      codeBuilder.add("%L,\n", input.code)
    }
    codeBuilder.add("⇤)\n")

    if (resultName == null || resultType == null) return KtExpression.Unit

    return KtExpression.named(resultType, resultName)
  }
}
