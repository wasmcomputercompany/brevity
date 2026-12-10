package dev.wasmo.brevity.kotlin.generator

import com.squareup.kotlinpoet.ClassName
import dev.wasmo.brevity.DeclarationIndex
import dev.wasmo.brevity.IssueCollector
import dev.wasmo.brevity.TypeName
import dev.wasmo.brevity.collectNoIssuesOrThrow
import dev.wasmo.brevity.io.IoWitPackageReader
import dev.wasmo.brevity.io.validation.buildSymbolTable
import dev.wasmo.brevity.ir.IrInterface
import dev.wasmo.brevity.ir.IrMapper
import dev.wasmo.brevity.ir.IrWitPackage
import dev.wasmo.brevity.kotlin.KotlinMapper
import dev.wasmo.brevity.kotlin.abi.AbiFunction
import dev.wasmo.brevity.kotlin.abi.AbiInterface
import dev.wasmo.brevity.kotlin.abi.AbiResource
import dev.wasmo.brevity.kotlin.abi.AbiWorld
import dev.wasmo.brevity.kotlin.code.GuestPlatform
import dev.wasmo.brevity.kotlin.code.HostPlatform
import dev.wasmo.brevity.kotlin.encoders.EncoderFactory
import okio.FileSystem
import okio.Path

/**
 * A precompiled set of source, analyzed and ready to emit code.
 */
class WitBridgeGenerator private constructor(
  val guest: GuestGenerator,
  val host: HostGenerator,
  val api: ApiGenerator,
) {
  fun generate(): ProjectSpec {
    val specs = buildList {
      addAll(host.generate())
      addAll(guest.generate())
      addAll(api.generate())
    }

    return ProjectSpec(specs)
  }

  interface Validation {
    context(issueCollector: IssueCollector)
    fun validate(declarationIndex: DeclarationIndex)
  }

  companion object {
    /**
     * Perform all necessary precompilation analysis and validation necessary to generate code.
     */
    context(issueCollector: IssueCollector)
    fun precompile(
      fileSystem: FileSystem,
      packageDirectories: Collection<Path>,
      irFilter: (List<IrWitPackage>) -> List<IrWitPackage> = { it },
      validations: List<Validation> = listOf(RecursionValidator()),
      customTypeMappings: Map<String, String> = mapOf(),
      exceptionTypes: Set<String> = setOf(),
    ): WitBridgeGenerator? = with(issueCollector) {

      val packageReader = collectNoIssuesOrThrow { IoWitPackageReader(fileSystem) }

      val ioToplevelPackages = packageDirectories.map { directory ->
        packageReader.read(directory)
      }

      // Abort if any errors were reported during parsing. We must not proceed to linking as the
      // top-level symbols may contain placeholders.
      throwIfNotEmpty()

      val symbolTable = ioToplevelPackages.buildSymbolTable()
        ?: return null

      val irMapper = IrMapper(ioToplevelPackages, symbolTable)

      val irPackages = irFilter(irMapper.map())

      val declarationIndex = DeclarationIndex(irPackages)

      val kotlinMapper = KotlinMapper(
        customTypeMappings = declarationIndex.createTypeMappings(customTypeMappings),
        exceptionTypes = declarationIndex.exceptionTypes(exceptionTypes),
      )
      validations.forEach { it.validate(declarationIndex) }
      val apiFunctionFactory = ApiFunctionFactory()

      val guestGenerator = guestGenerator(
        kotlinMapper = kotlinMapper,
        declarationIndex = declarationIndex,
        irPackages = irPackages,
        apiFunctionFactory = apiFunctionFactory,
      )
      val hostGenerator = hostGenerator(
        kotlinMapper = kotlinMapper,
        declarationIndex = declarationIndex,
        irPackages = irPackages,
        apiFunctionFactory = apiFunctionFactory,
      )
      val apiGenerator = apiGenerator(
        kotlinMapper = kotlinMapper,
        declarationIndex = declarationIndex,
        irPackages = irPackages,
        apiFunctionFactory = apiFunctionFactory,
      )
      WitBridgeGenerator(
        guest = guestGenerator,
        host = hostGenerator,
        api = apiGenerator,
      )
    }

    private fun hostGenerator(
      kotlinMapper: KotlinMapper,
      declarationIndex: DeclarationIndex,
      irPackages: List<IrWitPackage>,
      apiFunctionFactory: ApiFunctionFactory,
    ): HostGenerator {
      val platform = HostPlatform
      val encoderFactory = EncoderFactory(
        kotlinMapper = kotlinMapper,
        declarationIndex = declarationIndex,
      )
      val abiFunctionFactory = AbiFunction.Factory(
        kotlinMapper = kotlinMapper,
        encoderFactory = encoderFactory,
      )
      val abiResourceFactory = AbiResource.Factory(
        kotlinMapper = kotlinMapper,
        abiFunctionFactory = abiFunctionFactory,
      )
      val abiInterfaceFactory = AbiInterface.Factory(
        declarationIndex = declarationIndex,
        abiResourceFactory = abiResourceFactory,
        abiFunctionFactory = abiFunctionFactory,
      )
      val abiWorldFactory = AbiWorld.Factory(
        abiInterfaceFactory = abiInterfaceFactory,
        abiResourceFactory = abiResourceFactory,
        abiFunctionFactory = abiFunctionFactory,
        encoderFactory = encoderFactory,
        kotlinMapper = kotlinMapper,
      )
      val worlds = abiWorldFactory.createAll(irPackages)
      val platformFunctionFactory = PlatformFunctionFactory(
        apiFunctionFactory = apiFunctionFactory,
        platform = platform,
      )
      return HostGenerator(
        platformFunctionFactory = platformFunctionFactory,
        kotlinMapper = kotlinMapper,
        platform = platform,
        worlds = worlds,
      )
    }

    private fun guestGenerator(
      kotlinMapper: KotlinMapper,
      declarationIndex: DeclarationIndex,
      irPackages: List<IrWitPackage>,
      apiFunctionFactory: ApiFunctionFactory,
    ): GuestGenerator {
      val platform = GuestPlatform
      val encoderFactory = EncoderFactory(
        kotlinMapper = kotlinMapper,
        declarationIndex = declarationIndex,
      )
      val abiFunctionFactory = AbiFunction.Factory(
        kotlinMapper = kotlinMapper,
        encoderFactory = encoderFactory,
      )
      val abiResourceFactory = AbiResource.Factory(
        kotlinMapper = kotlinMapper,
        abiFunctionFactory = abiFunctionFactory,
      )
      val abiInterfaceFactory = AbiInterface.Factory(
        declarationIndex = declarationIndex,
        abiResourceFactory = abiResourceFactory,
        abiFunctionFactory = abiFunctionFactory,
      )
      val abiWorldFactory = AbiWorld.Factory(
        abiInterfaceFactory = abiInterfaceFactory,
        abiResourceFactory = abiResourceFactory,
        abiFunctionFactory = abiFunctionFactory,
        encoderFactory = encoderFactory,
        kotlinMapper = kotlinMapper,
      )
      val worlds = abiWorldFactory.createAll(irPackages)
      val platformFunctionFactory = PlatformFunctionFactory(
        apiFunctionFactory = apiFunctionFactory,
        platform = platform,
      )
      return GuestGenerator(
        platform = platform,
        kotlinMapper = kotlinMapper,
        platformFunctionFactory = platformFunctionFactory,
        worlds = worlds,
      )
    }

    private fun apiGenerator(
      kotlinMapper: KotlinMapper,
      declarationIndex: DeclarationIndex,
      irPackages: List<IrWitPackage>,
      apiFunctionFactory: ApiFunctionFactory,
    ): ApiGenerator {
      val encoderFactory = EncoderFactory(
        kotlinMapper = kotlinMapper,
        declarationIndex = declarationIndex,
      )
      val abiFunctionFactory = AbiFunction.Factory(
        kotlinMapper = kotlinMapper,
        encoderFactory = encoderFactory,
      )
      val abiResourceFactory = AbiResource.Factory(
        kotlinMapper = kotlinMapper,
        abiFunctionFactory = abiFunctionFactory,
      )
      val abiInterfaceFactory = AbiInterface.Factory(
        declarationIndex = declarationIndex,
        abiFunctionFactory = abiFunctionFactory,
        abiResourceFactory = abiResourceFactory,
      )
      val abiWorldFactory = AbiWorld.Factory(
        abiInterfaceFactory = abiInterfaceFactory,
        abiResourceFactory = abiResourceFactory,
        abiFunctionFactory = abiFunctionFactory,
        encoderFactory = encoderFactory,
        kotlinMapper = kotlinMapper,
      )
      val worlds = abiWorldFactory.createAll(irPackages)
      val interfaces = irPackages.flatMap { it.services }
        .filterIsInstance<IrInterface>()
        .map { abiInterfaceFactory.createForApiOnly(it) }
      val resources = abiResourceFactory.createForApiOnly(irPackages)
      return ApiGenerator(
        kotlinMapper = kotlinMapper,
        apiFunctionFactory = apiFunctionFactory,
        worlds = worlds,
        interfaces = interfaces,
        resources = resources,
      )
    }
  }
}

private fun DeclarationIndex.createTypeMappings(
  witToKotlin: Map<String, String>,
): Map<TypeName.Declared, ClassName> {
  return witToKotlin.entries.associate { (key, value) ->
    val typeName = getDeclaredType(key)
      ?: error("WIT type not found: '$key'")
    typeName to ClassName.bestGuess(value)
  }
}

private fun DeclarationIndex.exceptionTypes(
  witTypeNames: Set<String>,
): Set<TypeName.Declared> {
  return witTypeNames
    .map { getDeclaredType(it) ?: error("WIT type not found: '$it'") }
    .toSet()
}
