package dev.wasmo.brevity.kotlin.generator

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import dev.wasmo.brevity.FunctionName
import dev.wasmo.brevity.kotlin.abi.AbiFunction
import dev.wasmo.brevity.kotlin.abi.AbiLower
import dev.wasmo.brevity.kotlin.abi.AbiService
import dev.wasmo.brevity.kotlin.code.CodeBuilder
import dev.wasmo.brevity.kotlin.code.HostPlatform
import dev.wasmo.brevity.kotlin.code.Platform
import dev.wasmo.brevity.kotlin.encoders.CoreType
import dev.wasmo.brevity.kotlin.expressions.Expression
import dev.wasmo.brevity.kotlin.expressions.valueExpression

/**
 * The Kotlin implementation of a WIT function. These functions implement the interface generated
 * by [ApiFunctionFactory].
 */
class PlatformFunctionFactory(
  private val apiFunctionFactory: ApiFunctionFactory,
  private val platform: Platform,
) {
  fun create(
    encoderFunctionCollector: EncoderFunctionCollector,
    streamBindingsCollector: StreamBindingsCollector,
    bridge: CodeBlock,
    abiService: AbiService,
    abiFunction: AbiFunction,
  ): FunSpec {
    return apiFunctionFactory.builder(abiFunction)
      .addModifiers(
        when (abiFunction.name) {
          is FunctionName.ResourceDrop -> listOf()
          else -> listOf(KModifier.OVERRIDE)
        },
      )
      .apply {
        val codeBuilder = CodeBuilder(
          bridge = bridge,
          platform = platform,
          nameAllocator = abiFunction.newNameAllocator(),
        )

        context(codeBuilder) {
          if (codeBuilder.platform is HostPlatform) {
            codeBuilder.addStatement("%L.hostThread.check()", codeBuilder.bridge)
          }

          val abiLower = AbiLower(
            functionEncoder = FunctionEncoder(
              encoderFunctionCollector = encoderFunctionCollector,
              streamBindingsCollector = streamBindingsCollector,
              service = abiService,
              function = abiFunction,
            ),
            resourceId = when {
              abiFunction.isResource -> Expression(
                type = CoreType.I32.kotlinCoreType,
                nameHint = "rep",
                code = CodeBlock.of("this.%N", "rep"),
                immediate = true,
              )

              else -> null
            },
          )
          val returnValue = abiLower(abiFunction.parameters.liftedSpecs.map { it.valueExpression })

          codeBuilder.platform.afterLiftResult()

          val resultValue = abiFunction.result.value
          if (resultValue != null) {
            codeBuilder.add("return %L", returnValue.code)
          }
        }
        addCode(codeBuilder.build())
      }
      .build()
  }
}
