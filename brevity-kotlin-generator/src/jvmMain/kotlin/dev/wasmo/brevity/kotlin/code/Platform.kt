package dev.wasmo.brevity.kotlin.code

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.TypeName as KtTypeName
import dev.wasmo.brevity.Identifier
import dev.wasmo.brevity.Orientation
import dev.wasmo.brevity.TypeName
import dev.wasmo.brevity.kotlin.abi.AbiFunction
import dev.wasmo.brevity.kotlin.abi.AbiInterface
import dev.wasmo.brevity.kotlin.abi.AbiService
import dev.wasmo.brevity.kotlin.abi.AbiWorld
import dev.wasmo.brevity.kotlin.encoders.CoreType
import dev.wasmo.brevity.kotlin.encoders.IntegerType
import dev.wasmo.brevity.kotlin.encoders.integerType
import dev.wasmo.brevity.kotlin.expressions.KtExpression
import dev.wasmo.brevity.kotlin.expressions.Computation

/**
 * Abstracts over the differences in Wasm APIs like Kotlin/Wasm and Chicory.
 */
interface Platform {
  val identifier: Identifier

  val addressType: KtTypeName

  val bridgeType: KtTypeName

  /** Creates block that can allocate memory. Terminated it with [endMemoryAllocationScope]. */
  context(codeBuilder: CodeBuilder)
  fun beginMemoryAllocationScope(): MemoryAllocator

  context(codeBuilder: CodeBuilder)
  fun endMemoryAllocationScope()

  /** Gets a [MemoryAllocator] from a parameter or local variable named [name]. */
  fun getMemoryAllocator(name: String): MemoryAllocator

  /** Convert an I32 to a pointer. */
  fun liftAddress(address: CodeBlock): CodeBlock

  /** Convert a pointer to an I32. */
  fun lowerAddress(address: CodeBlock): CodeBlock

  /** Returns an expression to get an instance of [world]. */
  fun getParent(world: AbiWorld): KtExpression

  /** Returns an expression to get an instance of [service] in [world]. */
  fun getParent(world: AbiWorld, service: AbiInterface): KtExpression

  /** Frees any memory no longer necessary after lifting parameters. */
  context(codeBuilder: CodeBuilder)
  fun afterLiftParameters() {
  }

  /** Frees any memory no longer necessary after lifting the return value. */
  context(codeBuilder: CodeBuilder)
  fun afterLiftResult() {
  }

  fun runtimeValueToCoreValue(value: CodeBlock, coreType: CoreType) = value

  fun coreValueToRuntimeValue(value: CodeBlock, coreType: CoreType) = value

  /** Loads a string from linear memory. */
  context(codeBuilder: CodeBuilder)
  fun loadString(address: CodeBlock, byteCount: CodeBlock): CodeBlock

  /**
   * Allocates a spot for [string] in linear memory and writes it there. Returns the string's
   * address and byte count.
   */
  context(codeBuilder: CodeBuilder)
  fun storeString(
    memoryAllocator: MemoryAllocator,
    string: CodeBlock,
  ): Pair<CodeBlock, CodeBlock>

  context(codeBuilder: CodeBuilder)
  fun load(
    baseAddress: CodeBlock,
    offset: Int,
    type: CoreType,
  ): CodeBlock = load(baseAddress, offset, type.integerType)

  context(codeBuilder: CodeBuilder)
  fun load(
    baseAddress: CodeBlock,
    offset: Int = 0,
    type: IntegerType,
  ): CodeBlock

  context(codeBuilder: CodeBuilder)
  fun store(
    baseAddress: CodeBlock,
    offset: Int = 0,
    type: CoreType,
    value: CodeBlock,
  ) = store(baseAddress, offset, type.integerType, value)

  context(codeBuilder: CodeBuilder)
  fun store(
    baseAddress: CodeBlock,
    offset: Int = 0,
    type: IntegerType,
    value: CodeBlock,
  )

  fun createLowered(
    abiService: AbiService,
    abiFunction: AbiFunction,
  ): Computation

  context(codeBuilder: CodeBuilder)
  fun liftResource(
    id: CodeBlock,
    resourceApiName: ClassName,
    resourceImplementationName: ClassName,
    orientation: Orientation,
  ): CodeBlock

  context(codeBuilder: CodeBuilder)
  fun lowerResource(
    resource: CodeBlock,
    resourceType: TypeName.Declared,
    orientation: Orientation,
  ): CodeBlock
}
