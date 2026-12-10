package dev.wasmo.brevity.kotlin

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.MemberName.Companion.member
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STAR
import com.squareup.kotlinpoet.TypeName as KtTypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import dev.wasmo.brevity.ServiceName
import dev.wasmo.brevity.TypeName
import dev.wasmo.brevity.kotlin.generator.IdentityTypeMapper
import dev.wasmo.brevity.kotlin.generator.QualifiedSpec
import dev.wasmo.brevity.kotlin.generator.RealTypeMapper
import dev.wasmo.brevity.kotlin.generator.Symbols
import dev.wasmo.brevity.kotlin.generator.TypeMapper
import dev.wasmo.brevity.kotlin.generator.kotlinApi
import dev.wasmo.brevity.kotlin.generator.lowerCamelCase
import dev.wasmo.brevity.kotlin.generator.upperCamelCase

/**
 * Maps WIT types to Kotlin types.
 *
 * This accepts custom mappings to override the default behavior.
 */
class KotlinMapper(
  private val customTypeMappings: Map<TypeName.Declared, KtTypeName> = mapOf(),
  private val exceptionTypes: Set<TypeName.Declared> = setOf(),
) {
  init {
    val collision = customTypeMappings.keys.intersect(exceptionTypes)
    check(collision.isEmpty()) {
      """
      |unexpected collision between custom types and custom exceptions:
      |  ${collision.joinToString(separator = "\n  ")}
      """.trimMargin()
    }
  }

  /** Returns the Kotlin type for [name], honoring any custom type mappings that exist. */
  fun get(name: TypeName.Declared): KtTypeName {
    val mapping = customTypeMappings[name]
    if (mapping != null) return mapping

    return getAbiClassName(name)
  }

  /**
   * Returns the generated Application Binary Interface (ABI) class for [name], which is nested in
   * its enclosing world or interface.
   *
   * If the declared type is mapped, it is nested in the Adapters interface
   *
   * If the declared type's enclosing service is named 'types', the declared type is promoted to the
   * enclosing package.
   */
  fun getAbiClassName(name: TypeName.Declared): ClassName {
    return when {
      customTypeMappings[name] != null -> {
        getAdaptersInterfaceName(name)
          .nestedClass("${name.serviceName.upperCamelCase}${name.upperCamelCase}")
      }

      name.serviceName.name.name == "types" -> ClassName(
        name.serviceName.packageName.kotlinApi,
        name.upperCamelCase,
      )

      else -> ClassName(
        name.serviceName.packageName.kotlinApi,
        name.serviceName.upperCamelCase,
        name.upperCamelCase,
      )
    }
  }

  /** Map WIT types to Kotlin types. */
  fun get(name: TypeName): KtTypeName {
    val mapping = customTypeMappings[name]
    if (mapping != null) return mapping

    return when (name) {
      TypeName.Bool -> Symbols.Kotlin.Boolean
      TypeName.S8 -> Symbols.Kotlin.Byte
      TypeName.S16 -> Symbols.Kotlin.Short
      TypeName.S32 -> Symbols.Kotlin.Int
      TypeName.S64 -> Symbols.Kotlin.Long
      TypeName.U8 -> Symbols.Kotlin.UByte
      TypeName.U16 -> Symbols.Kotlin.UShort
      TypeName.U32 -> Symbols.Kotlin.UInt
      TypeName.U64 -> Symbols.Kotlin.ULong
      TypeName.F32 -> Symbols.Kotlin.Float
      TypeName.F64 -> Symbols.Kotlin.Double
      TypeName.Char -> Symbols.Kotlin.Int
      TypeName.String -> Symbols.Kotlin.String
      is TypeName.Borrow -> get(name.type)
      is TypeName.List if name.size != null -> {
        LIST.parameterizedBy(get(name.type))
      }

      is TypeName.List -> when (name.type) {
        TypeName.Bool -> Symbols.Kotlin.BooleanArray
        TypeName.S8 -> Symbols.Okio.ByteString
        TypeName.S16 -> Symbols.Kotlin.ShortArray
        TypeName.S32 -> Symbols.Kotlin.IntArray
        TypeName.S64 -> Symbols.Kotlin.LongArray
        TypeName.U8 -> Symbols.Okio.ByteString
        TypeName.U16 -> Symbols.Kotlin.UShortArray
        TypeName.U32 -> Symbols.Kotlin.UIntArray
        TypeName.U64 -> Symbols.Kotlin.ULongArray
        TypeName.F32 -> Symbols.Kotlin.FloatArray
        TypeName.F64 -> Symbols.Kotlin.DoubleArray
        else -> LIST.parameterizedBy(get(name.type))
      }

      is TypeName.Map -> Symbols.KotlinCollections.Map.parameterizedBy(
        get(name.key),
        get(name.value),
      )

      // TODO: Known gap: option<option<T>> and option<T> both map to T? so there is not way to
      //  express some(none). We could fix this by introducing a type for the nested case.
      is TypeName.Option -> get(name.type).copy(nullable = true)
      is TypeName.Result -> Symbols.Brevity.Result.parameterizedBy(
        name.ok?.let { get(it) } ?: STAR,
        name.error?.let { get(it) } ?: STAR,
      )

      is TypeName.Declared -> get(name)

      is TypeName.Stream -> {
        val elementType = name.type?.let { get(it) } ?: UNIT
        Symbols.Brevity.streamReceiver(name.cardinality).parameterizedBy(elementType)
      }

      is TypeName.Tuple -> when (name.types.size) {
        2 -> Symbols.Kotlin.Pair.parameterizedBy(
          *name.types.map { get(it) }.toTypedArray(),
        )

        3 -> Symbols.Kotlin.Triple.parameterizedBy(
          *name.types.map { get(it) }.toTypedArray(),
        )

        4 -> Symbols.Brevity.Quad.parameterizedBy(
          *name.types.map { get(it) }.toTypedArray(),
        )

        else -> {
          val elementType = name.types.toSet().singleOrNull()?.let { get(it) } ?: STAR
          Symbols.KotlinCollections.List.parameterizedBy(elementType)
        }
      }
    }
  }

  /** Returns declarations of the `Adapter` interfaces that perform custom type mappings. */
  fun adapterInterfaces(): List<QualifiedSpec> {
    val result = mutableMapOf<ClassName, TypeSpec.Builder>()

    for ([witType, target] in customTypeMappings) {
      result.putMapping(witType, target)
    }
    for (witType in exceptionTypes) {
      result.putMapping(witType, Symbols.Kotlin.Exception)
    }

    return result.map { (className, typeSpecBuilder) ->
      QualifiedSpec.Type(
        parent = QualifiedSpec.Parent.File(
          sourceSet = QualifiedSpec.SourceSet.CommonMain,
          packageName = className.packageName,
          fileName = className.simpleName,
        ),
        className = className,
        type = typeSpecBuilder.build(),
      )
    }
  }

  private fun MutableMap<ClassName, TypeSpec.Builder>.putMapping(
    witType: TypeName.Declared,
    ktType: KtTypeName,
  ) {
    val memberName = typeAdapter(witType)
    val adaptersClassName = getAdaptersInterfaceName(witType)

    val typeSpecBuilder = getOrPut(adaptersClassName) {
      TypeSpec.interfaceBuilder(adaptersClassName)
        .addModifiers(KModifier.INTERNAL)
        .addKdoc(
          """
          |Declare an object named `RealAdapters` in this module's commonMain.
          |The object will be used by generated code to convert ABI types to
          |API types.
          |
          |```
          |package ${memberName.packageName}
          |
          |internal object RealAdapters : Adapters {
          |  ...
          |}
          |```
          """.trimMargin(),
        )
    }

    typeSpecBuilder.addProperty(
      PropertySpec.builder(
        memberName.simpleName,
        Symbols.Brevity.WitAdapter.parameterizedBy(
          getAbiClassName(witType),
          ktType,
        ),
      ).build(),
    )
  }

  private fun getAdaptersInterfaceName(memberName: TypeName.Declared) =
    ClassName(memberName.serviceName.packageName.kotlinApi, "Adapters")

  private fun getAdaptersObjectName(memberName: TypeName.Declared) =
    ClassName(memberName.serviceName.packageName.kotlinApi, "RealAdapters")

  fun typeMapper(typeName: TypeName): TypeMapper {
    val declaredTypeName = typeName as? TypeName.Declared
      ?: return IdentityTypeMapper(get(typeName))
    val customType = customTypeMappings[declaredTypeName]
      ?: return IdentityTypeMapper(get(typeName))
    return RealTypeMapper(
      adapter = typeAdapter(declaredTypeName),
      type = customType,
    )
  }

  /**
   * Returns the custom mapper for the `result<success, error>` error value, or null if none is set.
   */
  fun exceptionMapper(typeName: TypeName): TypeMapper? {
    val declaredTypeName = typeName as? TypeName.Declared ?: return null
    if (declaredTypeName !in exceptionTypes) return null
    return RealTypeMapper(
      adapter = typeAdapter(declaredTypeName),
      type = Symbols.Kotlin.Exception,
    )
  }

  fun typeAdapter(name: TypeName.Declared) =
    getAdaptersObjectName(name).member("${name.serviceName.lowerCamelCase}${name.upperCamelCase}")

  private val ServiceName.lowerCamelCase: String
    get() = name.lowerCamelCase

  private val ServiceName.upperCamelCase: String
    get() = name.upperCamelCase

  private val TypeName.Declared.upperCamelCase: String
    get() = name.upperCamelCase
}
