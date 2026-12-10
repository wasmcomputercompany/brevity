package dev.wasmo.brevity.kotlin.abi

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.NameAllocator
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.UNIT
import dev.wasmo.brevity.FunctionName
import dev.wasmo.brevity.FunctionName.StreamOp
import dev.wasmo.brevity.Identifier
import dev.wasmo.brevity.Orientation
import dev.wasmo.brevity.Orientation.Export
import dev.wasmo.brevity.Orientation.Import
import dev.wasmo.brevity.TypeName as WitTypeName
import dev.wasmo.brevity.TypeName.Stream.Cardinality
import dev.wasmo.brevity.ir.IrFunction
import dev.wasmo.brevity.ir.IrResource
import dev.wasmo.brevity.ir.IrStream
import dev.wasmo.brevity.ir.IrTypeDeclaration
import dev.wasmo.brevity.kotlin.KotlinMapper
import dev.wasmo.brevity.kotlin.encoders.AbstractRecordEncoder
import dev.wasmo.brevity.kotlin.encoders.CoreType
import dev.wasmo.brevity.kotlin.encoders.Encoder
import dev.wasmo.brevity.kotlin.encoders.EncoderFactory
import dev.wasmo.brevity.kotlin.encoders.IntEncoder
import dev.wasmo.brevity.kotlin.generator.Symbols
import dev.wasmo.brevity.kotlin.generator.TypeMapper
import dev.wasmo.brevity.kotlin.generator.cancelFunctionName
import dev.wasmo.brevity.kotlin.generator.dropFunctionName
import dev.wasmo.brevity.kotlin.generator.ioFunctionName
import dev.wasmo.brevity.kotlin.generator.kotlinCoreType
import dev.wasmo.brevity.kotlin.generator.kotlinIdentifier
import dev.wasmo.brevity.kotlin.generator.lowerCamelCase
import dev.wasmo.brevity.kotlin.generator.newFunctionName

/**
 * Describes a function from the perspective of the ABI.
 *
 * This function knows if it's imported or exported, and can compute call structure based on that.
 *
 * Each [IrFunction] corresponds to one or more instances of this class:
 *
 *  * Synchronous calls are mapped to a single instance.
 *
 *  * Exported async calls are mapped to two instances in the same orientation:
 *    [FunctionName.Transform.AsyncExport] and [FunctionName.Transform.AsyncExportCallback], and one
 *    instance in the mirror orientation, [FunctionName.Transform.TaskReturn].
 *
 *  * Imported async calls use [FunctionName.Transform.AsyncImport].
 */
data class AbiFunction(
  val name: FunctionName,
  val kotlinIdentifier: Identifier,
  val documentation: String? = null,
  val parameters: Parameters,
  val result: Result = Result.Void,
  val orientation: Orientation,
  val asyncExportCallback: AbiFunction? = null,
  private val nameAllocator: NameAllocator,
) {
  val kotlinName: String
    get() = kotlinIdentifier.lowerCamelCase

  val async: Boolean
    get() = isTask || isSubtask
  val isTask: Boolean
    get() = name.transform == FunctionName.Transform.AsyncExport
  val isSubtask: Boolean
    get() = name.transform == FunctionName.Transform.AsyncImport

  /** Returns true if this function is not exposed to the application layer. */
  val isSynthetic: Boolean
    get() = name.transform == FunctionName.Transform.TaskReturn ||
      name.transform == FunctionName.Transform.AsyncExportCallback ||
      name is FunctionName.ResourceDrop ||
      name is FunctionName.ResourceNew ||
      name is FunctionName.StreamNew ||
      name is FunctionName.StreamIo ||
      name is FunctionName.StreamCancel ||
      name is FunctionName.StreamDrop

  val isResource: Boolean
    get() = parameters.resourceRep != null

  fun newNameAllocator() = nameAllocator.copy()

  val loweredParameterSpecs: List<ParameterSpec>
    get() = buildList {
      when (parameters) {
        is Parameters.Flattened -> {
          for (coreParameter in parameters.parameters) {
            addAll(coreParameter.loweredSpecs)
          }
        }

        is Parameters.Stored -> {
          add(parameters.addressSpec)
        }
      }

      if (result is Result.PointerParameter) {
        add(result.parameter)
      }
    }

  val loweredParameterTypes: List<CoreType>
    get() = buildList {
      when (parameters) {
        is Parameters.Flattened -> {
          for (coreParameter in parameters.parameters) {
            addAll(coreParameter.encoder.coreTypes)
          }
        }

        is Parameters.Stored -> {
          add(CoreType.Pointer)
        }
      }

      if (result is Result.PointerParameter) {
        add(CoreType.Pointer)
      }
    }

  sealed interface FlatParameter {
    val name: String
    val type: TypeName
    val encoder: Encoder
    val loweredSpecs: List<ParameterSpec>

    /** A regular parameter. */
    data class Value(
      override val name: String,
      override val type: TypeName,
      override val encoder: Encoder,
      override val loweredSpecs: List<ParameterSpec>,
    ) : FlatParameter

    /** The resource rep is a parameter when lowered, and the receiver when lifted. */
    data class ResourceRep(
      override val name: String,
    ) : FlatParameter {
      override val type: TypeName
        get() = INT
      override val encoder: Encoder
        get() = IntEncoder
      override val loweredSpecs: List<ParameterSpec>
        get() = listOf(ParameterSpec.builder(name, type).build())
    }
  }

  sealed interface Parameters {
    val parameters: List<FlatParameter>
    val lowerAllocates: Boolean
    val liftedSpecs: List<ParameterSpec>
      get() = parameters.filterIsInstance<FlatParameter.Value>()
        .map { ParameterSpec.builder(it.name, it.type).build() }
    val resourceRep: FlatParameter.ResourceRep?
      get() = parameters.filterIsInstance<FlatParameter.ResourceRep>().singleOrNull()

    class Flattened(
      override val parameters: List<FlatParameter>,
    ) : Parameters {
      override val lowerAllocates: Boolean
        get() = parameters.any { it.encoder.lowerAllocates }
    }

    class Stored(
      override val parameters: List<FlatParameter>,
      val addressSpec: ParameterSpec,
    ) : AbstractRecordEncoder(parameters.map { it.encoder }), Parameters {
      override val type: WitTypeName
        get() = WitTypeName.Tuple(parameters.map { it.encoder.type })

      override val instanceNameHint: String
        get() = "parameters"

      override fun fieldValuesToInstance(fieldValues: List<CodeBlock>) =
        error("no instance for a list of parameters")

      override fun instanceToFieldValues(record: CodeBlock) =
        error("no instance for a list of parameters")

      override val lowerAllocates: Boolean
        get() = true
    }
  }

  /**
   * What the lowered function returns. For certain call encodings this is unrelated to what the
   * lifted function returns.
   */
  val loweredReturnType: CoreType?
    get() {
      if (name.transform == FunctionName.Transform.AsyncImport) return CoreType.I32
      return when (result) {
        is Result.CallTaskReturn -> CoreType.I32
        is Result.PointerParameter -> null
        is Result.PointerReturn -> CoreType.Pointer
        is Result.SingleCoreValueReturn -> result.value.encoder.coreTypes.single()
        Result.Void -> null
      }
    }

  /** How the call result is transferred. */
  sealed interface Result {
    val value: ResultValue?

    /** The function does not return a value. */
    object Void : Result {
      override val value: ResultValue?
        get() = null
    }

    /** Encode the result as a single core value and return it. */
    data class SingleCoreValueReturn(
      override val value: ResultValue,
    ) : Result

    /** The callee allocates memory, writes the result there, and returns the address. */
    data class PointerReturn(
      override val value: ResultValue,
    ) : Result

    /** The caller allocates memory, and passes the address as a parameter. */
    data class PointerParameter(
      override val value: ResultValue,
      val parameter: ParameterSpec,
    ) : Result

    /**
     * Call a callback function to provide the result to the caller. The lowered function returns a
     * `PackedAsyncResult`
     */
    data class CallTaskReturn(
      override val value: ResultValue?,
      val taskReturn: AbiFunction,
    ) : Result
  }

  sealed interface ResultValue {
    /** Lifts and lowers to the value before any mapping is applied. */
    val encoder: Encoder

    /** The declared return type. */
    val type: TypeName

    /** The return type before any mapping is applied. */
    val unmappedReturnType: TypeName

    /** The function's Kotlin result is what is returned. */
    data class Identity(
      override val encoder: Encoder,
      override val type: TypeName,
    ) : ResultValue {
      override val unmappedReturnType: TypeName
        get() = type
    }

    /**
     * The function returns `Result<ok, error>`, and that's mapped to a return value and thrown
     * exception.
     */
    data class MappedException(
      override val encoder: Encoder,
      override val type: TypeName,
      val errorType: TypeName,
      val exceptionTypeMapper: TypeMapper,
    ) : ResultValue {
      override val unmappedReturnType: TypeName
        get() = Symbols.Brevity.Result.parameterizedBy(type, errorType)
    }
  }

  class Factory(
    private val kotlinMapper: KotlinMapper,
    private val encoderFactory: EncoderFactory,
  ) {
    /** Collect functions declared by and implemented by the enclosing service. */
    fun collectAllInstanceFunctions(
      listBuilder: MutableList<AbiFunction>,
      functions: List<IrFunction>,
      orientation: Orientation,
      isResource: Boolean = false,
      includeSyntheticFunctions: Boolean = true,
    ) {
      for (irFunction in functions) {
        // Skip functions collected by collectAllResourceFunctions().
        when (irFunction.functionName) {
          is FunctionName.Constructor, is FunctionName.Static -> continue
          else -> {}
        }

        collectAllForIrFunction(
          listBuilder = listBuilder,
          irFunction = irFunction,
          orientation = orientation,
          isResource = isResource,
          includeSyntheticFunctions = includeSyntheticFunctions,
        )
      }
    }

    fun collectAllForIrFunction(
      listBuilder: MutableList<AbiFunction>,
      irFunction: IrFunction,
      orientation: Orientation,
      isResource: Boolean = false,
      includeSyntheticFunctions: Boolean = true,
    ) {
      when {
        irFunction.async && orientation == Export -> {
          val taskReturn = taskReturn(
            irFunction = irFunction,
            orientation = orientation.mirror,
          )
          val asyncExportCallback = asyncExportCallback(
            irFunction = irFunction,
            isResource = isResource,
          )
          listBuilder += create(
            irFunction = irFunction,
            orientation = orientation,
            isResource = isResource,
            taskReturn = taskReturn,
            asyncExportCallback = asyncExportCallback,
          )
          if (includeSyntheticFunctions) {
            listBuilder += asyncExportCallback
            listBuilder += taskReturn
          }
        }

        else -> listBuilder += create(
          irFunction = irFunction,
          orientation = orientation,
          isResource = isResource,
        )
      }
    }

    /** Collect functions declared by a resource, and implemented by the enclosing service. */
    fun collectAllResourceFunctions(
      listBuilder: MutableList<AbiFunction>,
      types: List<IrTypeDeclaration>,
      orientation: Orientation,
      includeSyntheticFunctions: Boolean = true,
    ) {
      for (type in types) {
        if (type !is IrResource) continue

        listBuilder += resourceDrop(orientation, type.type)
        if (orientation == Export) {
          listBuilder += resourceNew(orientation, type.type)
        }

        for (function in type.functions) {
          when (function.functionName) {
            is FunctionName.Static, is FunctionName.Constructor -> collectAllForIrFunction(
              listBuilder = listBuilder,
              irFunction = function,
              orientation = orientation,
              includeSyntheticFunctions = includeSyntheticFunctions,
            )

            else -> continue
          }
        }
      }
    }

    private fun create(
      irFunction: IrFunction,
      orientation: Orientation,
      isResource: Boolean,
      taskReturn: AbiFunction? = null,
      asyncExportCallback: AbiFunction? = null,
    ): AbiFunction {
      check(taskReturn == null || orientation == Export)

      val nameAllocator = NameAllocator()
      val flatParameters = buildList {
        if (isResource) {
          add(flatParameterResourceRep(nameAllocator))
        }
        for (irParameter in irFunction.parameters) {
          add(flatParameter(irParameter.type, irParameter.name, nameAllocator))
        }
      }
      val name = when {
        irFunction.async -> irFunction.functionName.transform(
          transform = when (orientation) {
            Export -> FunctionName.Transform.AsyncExport
            Import -> FunctionName.Transform.AsyncImport
          },
        )

        else -> irFunction.functionName
      }
      return AbiFunction(
        name = name,
        kotlinIdentifier = irFunction.functionName.kotlinIdentifier,
        documentation = documentation(irFunction, flatParameters),
        parameters = parameters(flatParameters, nameAllocator, name),
        result = result(nameAllocator, irFunction, orientation, taskReturn),
        orientation = orientation,
        asyncExportCallback = asyncExportCallback,
        nameAllocator = nameAllocator,
      )
    }

    fun asyncExportCallback(
      irFunction: IrFunction,
      isResource: Boolean,
    ): AbiFunction {
      val nameAllocator = NameAllocator()
      val flatParameters = buildList {
        if (isResource) {
          add(flatParameterResourceRep(nameAllocator))
        }
        add(flatParameter(WitTypeName.U32, Identifier("event-code"), nameAllocator))
        add(flatParameter(WitTypeName.U32, Identifier("p1"), nameAllocator))
        add(flatParameter(WitTypeName.U32, Identifier("p2"), nameAllocator))
      }

      val name = irFunction.functionName.transform(
        transform = FunctionName.Transform.AsyncExportCallback,
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = irFunction.functionName.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        result = Result.SingleCoreValueReturn(ResultValue.Identity(IntEncoder, INT)),
        orientation = Export,
        nameAllocator = nameAllocator,
      )
    }

    fun taskReturn(
      irFunction: IrFunction,
      orientation: Orientation,
    ): AbiFunction {
      val nameAllocator = NameAllocator()
      val flatParameters = buildList {
        val returnType = irFunction.returnType
        if (returnType != null) {
          add(flatParameter(returnType, Identifier("lifted-result"), nameAllocator))
        }
      }

      val name = irFunction.functionName.transform(
        transform = FunctionName.Transform.TaskReturn,
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = irFunction.functionName.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        nameAllocator = nameAllocator,
        orientation = orientation,
      )
    }

    fun resourceNew(
      orientation: Orientation,
      resourceType: WitTypeName.Declared,
    ): AbiFunction {
      require(orientation == Export)

      val nameAllocator = NameAllocator()
      val flatParameters = listOf(
        flatParameter(WitTypeName.S32, Identifier("rep"), nameAllocator),
      )
      val result = Result.SingleCoreValueReturn(
        ResultValue.Identity(
          encoder = encoderFactory.get(WitTypeName.S32),
          type = kotlinMapper.get(WitTypeName.S32),
        ),
      )
      val name = FunctionName.ResourceNew(resourceType)
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        result = result,
        orientation = Import,
        nameAllocator = nameAllocator,
      )
    }

    fun resourceDrop(
      orientation: Orientation,
      resourceType: WitTypeName.Declared,
    ): AbiFunction {
      val nameAllocator = NameAllocator()
      val flatParameters = listOf(
        flatParameter(WitTypeName.S32, Identifier("index"), nameAllocator),
      )
      val name = FunctionName.ResourceDrop(
        type = resourceType,
        exportPrefix = orientation == Export,
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        orientation = Import,
        nameAllocator = nameAllocator,
      )
    }

    fun resourceClose(
      resourceType: WitTypeName.Declared,
      orientation: Orientation,
    ): AbiFunction {
      val nameAllocator = NameAllocator()
      val flatParameters = listOf(
        flatParameterResourceRep(nameAllocator),
      )
      val name = FunctionName.ResourceClose(resourceType)
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        orientation = orientation,
        nameAllocator = nameAllocator,
      )
    }

    fun streamNew(irStream: IrStream): AbiFunction {
      val name = irStream.newFunctionName()
      val nameAllocator = NameAllocator()
      val flatParameters = listOf<FlatParameter>()
      val result = Result.SingleCoreValueReturn(
        ResultValue.Identity(
          encoder = encoderFactory.get(WitTypeName.S64),
          type = kotlinMapper.get(WitTypeName.S64),
        ),
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        result = result,
        orientation = Import,
        nameAllocator = nameAllocator,
      )
    }

    fun streamIo(irStream: IrStream, streamOp: StreamOp): AbiFunction {
      val name = irStream.ioFunctionName(streamOp)
      val nameAllocator = NameAllocator()
      val flatParameters = buildList {
        add(flatParameter(WitTypeName.S32, Identifier("index"), nameAllocator))
        add(flatParameter(WitTypeName.S32, Identifier("address"), nameAllocator))
        if (name.cardinality == Cardinality.Stream) {
          add(flatParameter(WitTypeName.S32, Identifier("count"), nameAllocator))
        }
      }
      val result = Result.SingleCoreValueReturn(
        ResultValue.Identity(
          encoder = encoderFactory.get(WitTypeName.S32),
          type = kotlinMapper.get(WitTypeName.S32),
        ),
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        result = result,
        orientation = Import,
        nameAllocator = nameAllocator,
      )
    }

    fun streamCancel(irStream: IrStream, streamOp: StreamOp): AbiFunction {
      val name = irStream.cancelFunctionName(streamOp)
      val nameAllocator = NameAllocator()
      val flatParameters = listOf(
        flatParameter(WitTypeName.S32, Identifier("index"), nameAllocator),
      )
      val result = Result.SingleCoreValueReturn(
        ResultValue.Identity(
          encoder = encoderFactory.get(WitTypeName.S32),
          type = kotlinMapper.get(WitTypeName.S32),
        ),
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        result = result,
        orientation = Import,
        nameAllocator = nameAllocator,
      )
    }

    fun streamDrop(irStream: IrStream, streamOp: StreamOp): AbiFunction {
      val name = irStream.dropFunctionName(streamOp)
      val nameAllocator = NameAllocator()
      val flatParameters = listOf(
        flatParameter(WitTypeName.S32, Identifier("index"), nameAllocator),
      )
      return AbiFunction(
        name = name,
        kotlinIdentifier = name.kotlinIdentifier,
        parameters = parameters(flatParameters, nameAllocator, name),
        orientation = Import,
        nameAllocator = nameAllocator,
      )
    }

    private fun flatParameter(
      type: WitTypeName,
      name: Identifier,
      nameAllocator: NameAllocator,
    ): FlatParameter {
      val encoder = encoderFactory.get(type)
      val liftedName = nameAllocator.newName(name.lowerCamelCase)
      val liftedType = kotlinMapper.get(type)
      return FlatParameter.Value(
        name = liftedName,
        type = liftedType,
        encoder = encoder,
        loweredSpecs = encoder.coreTypes.withIndex().map { [v, coreType] ->
          val nameHint = encoder.nameHints?.getOrNull(v)
          val coreName = when {
            nameHint != null && encoder.coreTypes.size > 1 ->
              nameAllocator.newName(Identifier("$name-${nameHint.name}").lowerCamelCase)

            v == 0 -> liftedName
            else -> nameAllocator.newName(Identifier("$name${v + 1}").lowerCamelCase)
          }
          ParameterSpec.builder(
            coreName,
            coreType.kotlinCoreType,
          ).build()
        },
      )
    }

    private fun flatParameterResourceRep(nameAllocator: NameAllocator) =
      FlatParameter.ResourceRep(name = nameAllocator.newName("rep"))

    private fun parameters(
      flatParameters: List<FlatParameter>,
      nameAllocator: NameAllocator,
      name: FunctionName,
    ): Parameters {
      val maxFlatParameters = when {
        name.transform == FunctionName.Transform.AsyncImport -> 4
        else -> 16
      }
      return when {
        flatParameters.sumOf { it.loweredSpecs.size } <= maxFlatParameters ->
          Parameters.Flattened(flatParameters)

        else -> Parameters.Stored(
          parameters = flatParameters,
          addressSpec = ParameterSpec(
            nameAllocator.newName("parameterAddress"),
            CoreType.Pointer.kotlinCoreType,
          ),
        )
      }
    }

    private fun result(
      nameAllocator: NameAllocator,
      irFunction: IrFunction,
      orientation: Orientation,
      taskReturn: AbiFunction? = null,
    ): Result {
      val returnType = irFunction.returnType
      val value = resultValue(returnType)

      if (taskReturn != null) {
        return Result.CallTaskReturn(value, taskReturn)
      }
      if (value == null) {
        return Result.Void
      }
      if (!irFunction.async) {
        if (value.encoder.coreTypes.size == 1) return Result.SingleCoreValueReturn(value)
        if (orientation == Export) return Result.PointerReturn(value)
      }
      return Result.PointerParameter(
        value,
        ParameterSpec(
          nameAllocator.newName("resultParameter"),
          CoreType.Pointer.kotlinCoreType,
        ),
      )
    }

    /** Returns the result type for [returnType], mapping types and exceptions. */
    private fun resultValue(returnType: WitTypeName?): ResultValue? {
      if (returnType == null) return null

      val resultErrorType = (returnType as? WitTypeName.Result)?.error
      if (resultErrorType != null) {
        val exceptionMapper = kotlinMapper.exceptionMapper(resultErrorType)
        if (exceptionMapper != null) {
          return ResultValue.MappedException(
            encoder = encoderFactory.get(returnType),
            type = returnType.ok?.let { kotlinMapper.get(it) } ?: UNIT,
            errorType = kotlinMapper.get(resultErrorType),
            exceptionTypeMapper = exceptionMapper,
          )
        }
      }

      return ResultValue.Identity(
        encoder = encoderFactory.get(returnType),
        type = kotlinMapper.get(returnType),
      )
    }

    private fun documentation(
      value: IrFunction,
      parameters: List<FlatParameter>,
    ): String? {
      val result = buildString {
        val functionDocumentation = value.documentation
        if (functionDocumentation != null) {
          append(functionDocumentation.content.trimIndent())
          append("\n\n")
        }

        for ([index, parameter] in value.parameters.withIndex()) {
          val parameterDocumentation = parameter.documentation ?: continue
          append("@param ${parameters[index].name} ")
          append(parameterDocumentation.content.trimIndent().replace("\n", "\n  "))
          append("\n\n")
        }
      }

      return result.trim().takeIf { it.isNotEmpty() }
    }
  }
}
