package dev.wasmo.brevity.kotlin.generator

import com.squareup.kotlinpoet.DOUBLE
import com.squareup.kotlinpoet.FLOAT
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.TypeName as KtTypeName
import dev.wasmo.brevity.FunctionName
import dev.wasmo.brevity.FunctionName.StreamOp
import dev.wasmo.brevity.Identifier
import dev.wasmo.brevity.Orientation.Export
import dev.wasmo.brevity.ir.IrCase
import dev.wasmo.brevity.ir.IrExternalApi
import dev.wasmo.brevity.ir.IrField
import dev.wasmo.brevity.ir.IrFlag
import dev.wasmo.brevity.ir.IrStream
import dev.wasmo.brevity.kotlin.encoders.CoreType

const val kotlinPackagePrefix: String = "wit"

val IrCase.kotlinName: String
  get() = name.upperCamelCase

val IrField.kotlinName: String
  get() = name.lowerCamelCase

val IrFlag.kotlinName: String
  get() = name.lowerCamelCase

val FunctionName.kotlinIdentifier: Identifier
  get() {
    val resourcePrefix = when (this) {
      is FunctionName.Static -> "${parent.type.name}-"
      else -> ""
    }
    val transformSuffix = when (transform) {
      FunctionName.Transform.AsyncExportCallback -> "-$asyncLiftCallbackSuffix"
      FunctionName.Transform.TaskReturn -> "-$taskReturnSuffix"
      else -> ""
    }
    return when (this) {
      is FunctionName.Constructor -> parent.type.name
      is FunctionName.ResourceClose -> resourceCloseName
      is FunctionName.ResourceDrop -> Identifier("$resourcePrefix$resourceDropSuffix")
      is FunctionName.ResourceNew -> Identifier("$resourcePrefix$resourceNewSuffix")
      is FunctionName.StreamNew -> Identifier("${base.name}-stream-new$id")
      is FunctionName.StreamIo -> Identifier("${base.name}-stream-${op.verb}$id")
      is FunctionName.StreamCancel -> Identifier("${base.name}-stream-cancel-${op.verb}$id")
      is FunctionName.StreamDrop -> Identifier("${base.name}-stream-drop-${op.noun}$id")
      else -> Identifier("$resourcePrefix$name$transformSuffix")
    }
  }

val IrExternalApi.instanceName: String
  get() {
    val names = buildList {
      val plainName = plainName?.name
      if (plainName != null) {
        add(plainName)
      } else {
        if (serviceName.name.name == "types") {
          add(serviceName.packageName.names.last().name)
        }
        add(serviceName.name.name)
      }
    }
    return Identifier(names.joinToString(separator = "-")).lowerCamelCase
  }

val CoreType.kotlinCoreType: KtTypeName
  get() = when (this) {
    CoreType.I32 -> INT
    CoreType.I64 -> LONG
    CoreType.F32 -> FLOAT
    CoreType.F64 -> DOUBLE
    CoreType.Pointer -> INT
  }

fun IrStream.newFunctionName() = FunctionName.StreamNew(
  base = functionName,
  id = id,
  cardinality = type.cardinality,
  exportPrefix = orientation == Export,
)

fun IrStream.ioFunctionName(streamOp: StreamOp) = FunctionName.StreamIo(
  base = functionName,
  id = id,
  cardinality = type.cardinality,
  exportPrefix = orientation == Export,
  op = streamOp,
)

fun IrStream.cancelFunctionName(streamOp: StreamOp) = FunctionName.StreamCancel(
  base = functionName,
  id = id,
  cardinality = type.cardinality,
  exportPrefix = orientation == Export,
  op = streamOp,
)

fun IrStream.dropFunctionName(streamOp: StreamOp) = FunctionName.StreamDrop(
  base = functionName,
  id = id,
  cardinality = type.cardinality,
  exportPrefix = orientation == Export,
  op = streamOp,
)
