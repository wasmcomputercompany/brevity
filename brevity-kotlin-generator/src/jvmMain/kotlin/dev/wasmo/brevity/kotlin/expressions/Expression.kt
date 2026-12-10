package dev.wasmo.brevity.kotlin.expressions

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.UNIT
import dev.wasmo.brevity.kotlin.code.CodeBuilder

/**
 * A code block with associated name and type information.
 */
data class Expression(
  /** The static type of this expression. */
  val type: TypeName,

  /** Returns a name hint for this value, used by callers to create local variables for it. */
  val nameHint: String,

  val code: CodeBlock,

  /** True if assigning this expression to a local variable is not necessary. */
  val immediate: Boolean = false,
) {
  companion object {
    val Unit = Expression(
      type = UNIT,
      nameHint = "unit",
      code = CodeBlock.of("%T", UNIT),
      immediate = true,
    )

    fun named(
      type: TypeName,
      name: String,
    ) = Expression(
      type = type,
      nameHint = name,
      code = CodeBlock.of("%N", name),
      immediate = true,
    )
  }
}

/** Returns an expression that's immediate, introducing a local variable if necessary. */
context(codeBuilder: CodeBuilder)
fun Expression.makeImmediate(): Expression {
  if (immediate) return this

  val name = codeBuilder.newName(nameHint)
  codeBuilder.addStatement("val %N = %L", name, code)
  return Expression.named(type, name)
}

val ParameterSpec.valueExpression: Expression
  get() = Expression.named(type, name)
