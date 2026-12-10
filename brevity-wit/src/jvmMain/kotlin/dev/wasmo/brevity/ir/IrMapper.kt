package dev.wasmo.brevity.ir

import dev.wasmo.brevity.Documentation
import dev.wasmo.brevity.FunctionName
import dev.wasmo.brevity.Identifier
import dev.wasmo.brevity.Issue
import dev.wasmo.brevity.IssueCollector
import dev.wasmo.brevity.Location
import dev.wasmo.brevity.Orientation
import dev.wasmo.brevity.Orientation.Export
import dev.wasmo.brevity.Orientation.Import
import dev.wasmo.brevity.PackageName
import dev.wasmo.brevity.ServiceName
import dev.wasmo.brevity.TypeName
import dev.wasmo.brevity.io.IoCase
import dev.wasmo.brevity.io.IoEnum
import dev.wasmo.brevity.io.IoExternalApi
import dev.wasmo.brevity.io.IoField
import dev.wasmo.brevity.io.IoFlag
import dev.wasmo.brevity.io.IoFlags
import dev.wasmo.brevity.io.IoFunction
import dev.wasmo.brevity.io.IoInclude
import dev.wasmo.brevity.io.IoInlinePackage
import dev.wasmo.brevity.io.IoInterface
import dev.wasmo.brevity.io.IoNamedDeclaration
import dev.wasmo.brevity.io.IoParameter
import dev.wasmo.brevity.io.IoRecord
import dev.wasmo.brevity.io.IoResource
import dev.wasmo.brevity.io.IoTopLevelUse
import dev.wasmo.brevity.io.IoToplevelWitPackage
import dev.wasmo.brevity.io.IoTypeAlias
import dev.wasmo.brevity.io.IoTypeDeclaration
import dev.wasmo.brevity.io.IoTypeName
import dev.wasmo.brevity.io.IoUse
import dev.wasmo.brevity.io.IoVariant
import dev.wasmo.brevity.io.IoWitFile
import dev.wasmo.brevity.io.IoWitPackage
import dev.wasmo.brevity.io.IoWorld
import dev.wasmo.brevity.io.UsePath
import dev.wasmo.brevity.io.validation.IoSymbolTable
import dev.wasmo.brevity.pushIssueLocation

class IrMapper(
  private val packages: List<IoToplevelWitPackage>,
  private val ioSymbolTable: IoSymbolTable,
) {
  private val packageBuilders = mutableMapOf<PackageName, PackageBuilder>()

  internal class PackageBuilder {
    val documentation = mutableListOf<Documentation>()
    val services = mutableListOf<IrWitPackage.Service>()
  }

  context(issueCollector: IssueCollector)
  fun map(): List<IrWitPackage> {
    check(packageBuilders.isEmpty())

    for (ioPackage in packages) {
      addPackage(ioPackage)
    }

    val irStreamMapper = IrStreamMapper(
      services = packageBuilders.values.flatMap { it.services },
    )

    for (packageBuilder in packageBuilders.values) {
      for ((i, service) in packageBuilder.services.withIndex()) {
        if (service !is IrWorld) continue

        val streams = irStreamMapper.create(service)
        if (streams.isEmpty()) continue

        packageBuilder.services[i] = service.copy(streams = streams)
      }
    }

    return packageBuilders.map { (name, builder) ->
      IrWitPackage(
        packageDocumentation = when {
          builder.documentation.isEmpty() -> null
          else -> Documentation(builder.documentation.joinToString("\n") { it.content })
        },
        packageName = name,
        services = builder.services,
      )
    }
  }

  context(issueCollector: IssueCollector)
  private fun addPackage(ioPackage: IoWitPackage) {
    val builder = packageBuilders.getOrPut(ioPackage.packageName) { PackageBuilder() }

    context(builder) {
      for (item in ioPackage.items) {
        when (item) {
          is IoInterface -> item.interfaceToIr(ioPackage.packageName)
          is IoWorld -> item.worldToIr(ioPackage.packageName)
          is IoTopLevelUse -> {}
          is IoInlinePackage -> addPackage(item)
        }
      }
    }
  }

  context(builder: PackageBuilder, issueCollector: IssueCollector)
  private fun IoInterface.interfaceToIr(packageName: PackageName) = pushIssueLocation(location) {
    val serviceName = ServiceName(packageName, name)
    context(Context(serviceName)) {
      builder.services += IrInterface(
        documentation = documentation,
        gate = gate,
        location = location,
        serviceName = serviceName,
        items = items.mapNotNull { item ->
          item.interfaceItemToIrOrNull()
        },
      )
    }
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoInterface.Item.interfaceItemToIrOrNull(): IrInterface.Item? {
    return when (this) {
      is IoFunction -> functionToIr()
      is IoEnum -> enumToIr()
      is IoFlags -> flagsToIr()
      is IoRecord -> recordToIr()
      is IoResource -> resourceToIr()
      is IoTypeAlias -> typeAliasToIr()
      is IoVariant -> variantToIr()
      is IoUse -> null
    }
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoCase.caseToIr() = IrCase(
    documentation = documentation,
    gate = gate,
    location = location,
    name = name,
    type = type?.typeNameToIr(location),
  )

  context(context: Context, issueCollector: IssueCollector)
  private fun IoField.fieldToIr() = type.typeNameToIr(location)?.let { resolved ->
    IrField(
      documentation = documentation,
      gate = gate,
      location = location,
      name = name,
      type = resolved,
    )
  }

  context(context: Context)
  private fun IoFlag.flagToIr() = IrFlag(
    documentation = documentation,
    gate = gate,
    location = location,
    name = name,
  )

  context(context: Context, issueCollector: IssueCollector)
  private fun IoFunction.functionToIr(
    worldFunction: Boolean = false,
    orientation: Orientation? = null,
    resourceName: Identifier? = null,
  ): IrFunction {
    val resourceType = resourceName?.let {
      TypeName.Declared(context.serviceName, resourceName)
    }
    val parent = when {
      worldFunction && orientation == Export -> FunctionName.Parent.WorldExport(context.serviceName)
      worldFunction && orientation == Import -> FunctionName.Parent.WorldImport(context.serviceName)
      resourceType != null -> FunctionName.Parent.Resource(resourceType)
      else -> FunctionName.Parent.Interface(context.serviceName)
    }
    return IrFunction(
      documentation = documentation,
      gate = gate,
      location = location,
      async = async,
      parameters = parameters.mapNotNull { it.parameterToIr() },
      returnType = this.returnType?.typeNameToIr(location)
        ?: resourceType.takeIf { constructor },
      functionName = when {
        constructor -> FunctionName.Constructor(resourceType!!)
        static -> FunctionName.Static(resourceType!!, name)
        else -> FunctionName.Standard(parent, name)
      },
    )
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoParameter.parameterToIr() = type.typeNameToIr(location)?.let { resolved ->
    IrParameter(
      documentation = documentation,
      location = location,
      name = name,
      type = resolved,
    )
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoEnum.enumToIr() = IrEnum(
    documentation = documentation,
    gate = gate,
    location = location,
    type = TypeName.Declared(context.serviceName, name),
    cases = cases.map { it.caseToIr() },
  )

  context(context: Context)
  private fun IoFlags.flagsToIr() = IrFlags(
    documentation = documentation,
    gate = gate,
    location = location,
    type = TypeName.Declared(context.serviceName, name),
    flags = flags.map { it.flagToIr() },
  )

  context(context: Context, issueCollector: IssueCollector)
  private fun IoRecord.recordToIr() = IrRecord(
    documentation = documentation,
    gate = gate,
    location = location,
    type = TypeName.Declared(context.serviceName, name),
    fields = fields.mapNotNull { it.fieldToIr() },
  )

  context(context: Context, issueCollector: IssueCollector)
  private fun IoResource.resourceToIr() = pushIssueLocation(this.location) {
    IrResource(
      documentation = documentation,
      gate = gate,
      location = location,
      type = TypeName.Declared(context.serviceName, name),
      functions = functions.map {
        it.functionToIr(resourceName = name)
      },
    )
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoTypeAlias.typeAliasToIr() = target.typeNameToIr(location)?.let { resolvedTarget ->
    IrTypeAlias(
      documentation = documentation,
      gate = gate,
      location = location,
      type = TypeName.Declared(context.serviceName, name),
      target = resolvedTarget,
    )
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoVariant.variantToIr() = IrVariant(
    documentation = documentation,
    gate = gate,
    location = location,
    type = TypeName.Declared(context.serviceName, name),
    cases = cases.map { it.caseToIr() },
  )

  context(context: Context)
  private fun IoExternalApi.externalUsePathToIr(): IrExternalApi {
    val serviceName = path.usePathToIr()
    return IrExternalApi(
      documentation = documentation,
      gate = gate,
      location = location,
      plainName = plainName,
      serviceName = serviceName,
    )
  }

  context(context: Context)
  private fun UsePath.usePathToIr(): ServiceName = ServiceName(
    packageName = packageName ?: context.serviceName.packageName,
    name = name,
  )

  /**
   * Resolve an [IoTypeName] to an IR [TypeName].
   *
   * Typename resolution can fail, yielding null and raising an issue. It's still possible to
   * build an IR tree under these circumstances by propagating nulls and dropping values from lists,
   * but obviously that IR tree is no longer an accurate representation of the source.
   */
  context(context: Context, issueCollector: IssueCollector)
  internal fun IoTypeName.typeNameToIr(referenceSite: Location): TypeName? {
    return when (this) {
      IoTypeName.Bool -> TypeName.Bool
      IoTypeName.S8 -> TypeName.S8
      IoTypeName.S16 -> TypeName.S16
      IoTypeName.S32 -> TypeName.S32
      IoTypeName.S64 -> TypeName.S64
      IoTypeName.U8 -> TypeName.U8
      IoTypeName.U16 -> TypeName.U16
      IoTypeName.U32 -> TypeName.U32
      IoTypeName.U64 -> TypeName.U64
      IoTypeName.F32 -> TypeName.F32
      IoTypeName.F64 -> TypeName.F64
      IoTypeName.Char -> TypeName.Char
      IoTypeName.String -> TypeName.String
      is IoTypeName.Borrow -> type.typeNameToIr(referenceSite)?.let { TypeName.Borrow(it) }
      is IoTypeName.Declared -> declaredTypeToIr(referenceSite)
      is IoTypeName.Future -> TypeName.Stream(
        type?.let { it.typeNameToIr(referenceSite) ?: return@typeNameToIr null },
        TypeName.Stream.Cardinality.Future,
      )

      is IoTypeName.List -> type.typeNameToIr(referenceSite)?.let { TypeName.List(it, size) }
      is IoTypeName.Map -> (key.typeNameToIr(referenceSite) to value.typeNameToIr(referenceSite)).let { (resolvedKey, resolvedValue) ->
        if (resolvedKey != null && resolvedValue != null) {
          TypeName.Map(resolvedKey, resolvedValue)
        } else {
          null
        }
      }

      is IoTypeName.Option -> type.typeNameToIr(referenceSite)?.let { TypeName.Option(it) }
      is IoTypeName.Result -> (ok?.typeNameToIr(referenceSite) to error?.typeNameToIr(referenceSite)).let { (resolvedOk, resolvedError) ->
        TypeName.Result(resolvedOk, resolvedError)
      }

      is IoTypeName.Stream -> TypeName.Stream(
        type?.let { it.typeNameToIr(referenceSite) ?: return@typeNameToIr null },
        TypeName.Stream.Cardinality.Stream,
      )

      is IoTypeName.Tuple -> TypeName.Tuple(types.mapNotNull { it.typeNameToIr(referenceSite) })
    }
  }

  context(context: Context, issueCollector: IssueCollector)
  internal fun IoTypeName.Declared.declaredTypeToIr(referenceSite: Location): TypeName? {
    fun reportIssue(moreInfo: String?) {
      val addendum = if (moreInfo != null) {
        ", $moreInfo"
      } else {
        ""
      }
      issueCollector.report(
        Issue(
          "unable to find ${this@declaredTypeToIr} in ${context.serviceName}$addendum",
          referenceSite,
        ),
      )
    }

    val serviceNamePackageName = context.serviceName.packageName
    val witPackage = ioSymbolTable[serviceNamePackageName] ?: run {
      val moreInfo = when (val otherPackageName =
        ioSymbolTable.getCaseInsensitiveMatch(serviceNamePackageName)) {
        null -> "no package found by that name"
        else -> "no package found by that name, maybe you meant $otherPackageName"
      }
      reportIssue(moreInfo)
      return null
    }
    val service = ioSymbolTable[context.serviceName]
    if (service == null) {
      val moreInfo =
        when (val otherServiceName = ioSymbolTable.getCaseInsensitiveMatch(context.serviceName)) {
          null -> "no service found by that name"
          else -> "no service found by that name, maybe you meant $otherServiceName"
        }
      reportIssue(moreInfo)
      return null
    }
    val declarations = sequence {
      when (service) {
        is IoInterface -> yieldAll(service.items)
        is IoWorld -> yieldAll(service.items)
      }
    }

    var caseInsensitiveMatch: IoNamedDeclaration? = null
    val normalizedName = name.normalized()

    for (declaration in declarations) {
      when (declaration) {
        is IoTypeDeclaration -> {
          // Direct match.
          if (declaration.name == name) {
            return TypeName.Declared(
              serviceName = ServiceName(witPackage.packageName, context.serviceName.name),
              name = declaration.name,
            )
          } else if (declaration.name.normalized() == normalizedName) {
            caseInsensitiveMatch = declaration
          }
        }

        is IoUse -> {
          // Matched a 'use' statement that refers to another symbol.
          val itemMatch = declaration.items.firstOrNull { it.name == name }
          if (itemMatch != null) {
            val useContext = Context(
              ServiceName(
                packageName = declaration.path.packageName ?: serviceNamePackageName,
                name = declaration.path.name,
              ),
            )
            context(useContext) {
              return itemMatch.type.declaredTypeToIr(itemMatch.location)
            }
          } else {
            caseInsensitiveMatch =
              declaration.items.firstOrNull { it.name.normalized() == normalizedName }
                ?: caseInsensitiveMatch
          }
        }

        else -> {}
      }
    }

    reportIssue(
      if (caseInsensitiveMatch != null) {
        "maybe you meant ${caseInsensitiveMatch.name} at ${caseInsensitiveMatch.location}"
      } else {
        null
      },
    )

    return null
  }

  /** Collect includes recursively. */
  context(builder: PackageBuilder, issueCollector: IssueCollector)
  private fun IoWorld.worldToIr(packageName: PackageName) = pushIssueLocation(location) {
    val seed = IncludedWorld(
      packageName = packageName,
      world = this@worldToIr,
    )

    val set = LinkedHashSet<IncludedWorld>()
    seed.collectIncludesRecursively(set)

    val explicitImports = set.flatMap { included ->
      context(included.context) {
        included.world.imports.mapNotNull { it.worldApiToIr(Import) }
      }
    }
    val implicitImports = collectImplicitImports(set)

    builder.services += IrWorld(
      documentation = documentation,
      gate = gate,
      location = location,
      serviceName = ServiceName(packageName, name),
      types = set.flatMap { included ->
        context(included.context) {
          included.world.items.mapNotNull { it.worldItemToIrTypeDeclarationOrNull() }
        }
      },
      imports = explicitImports + implicitImports,
      exports = set.flatMap { included ->
        context(included.context) {
          included.world.exports.mapNotNull { it.worldApiToIr(Export) }
        }
      },
      streams = listOf(), // Placeholder; true value will be computed later.
    )
  }

  context(context: Context, issueCollector: IssueCollector)
  private fun IoWorld.Item.worldItemToIrTypeDeclarationOrNull(): IrTypeDeclaration? {
    return when (this) {
      is IoInclude -> null
      is IoEnum -> enumToIr()
      is IoFlags -> flagsToIr()
      is IoRecord -> recordToIr()
      is IoResource -> resourceToIr()
      is IoTypeAlias -> typeAliasToIr()
      is IoVariant -> variantToIr()
      is IoUse -> null
    }
  }

  /**
   * Returns null if the external API doesn't declare any functions. This is perfectly reasonable
   * to express in WIT, but not useful for generating bindings. (It also triggers name collisions
   * because some WASI worlds import multiple 'types' interfaces.)
   */
  context(context: Context, builder: PackageBuilder, issueCollector: IssueCollector)
  private fun IoWorld.Api.worldApiToIr(
    orientation: Orientation,
  ): IrWorld.Api? {
    return when (this) {
      is IoExternalApi -> externalUsePathToIr()
        .takeIf {
          val service = ioSymbolTable[it.serviceName]

          if (service is IoInterface) {
            return@takeIf service.declaresApis()
          }

          fun reportIssue(moreInfo: String) {
            issueCollector.report(
              Issue(
                "unable to find external interface ${it.serviceName}, $moreInfo",
                it.location,
              ),
            )
          }

          val caseInsensitiveServiceMatch = ioSymbolTable.getCaseInsensitiveMatch(it.serviceName)
          val packageMatch = ioSymbolTable[it.serviceName.packageName]
          val caseInsensitivePackageMatch =
            ioSymbolTable.getCaseInsensitiveMatch(it.serviceName.packageName)
          when {
            service is IoWorld -> reportIssue("I found it but it's a world, not an interface")
            caseInsensitiveServiceMatch != null -> reportIssue("maybe you meant $caseInsensitiveServiceMatch")
            packageMatch != null -> reportIssue("no such service in ${packageMatch.packageName}")
            caseInsensitivePackageMatch != null -> reportIssue("maybe you meant $caseInsensitivePackageMatch but there is no such service there either")
            else -> reportIssue("no such package")
          }

          false
        }

      is IoFunction -> functionToIr(
        worldFunction = true,
        orientation = orientation,
      )

      is IoInterface -> {
        if (!declaresApis()) return null
        interfaceToIr(context.serviceName.packageName)
        IrExternalApi(
          location = location,
          plainName = name,
          serviceName = ServiceName(context.serviceName.packageName, name),
        )
      }
    }
  }

  context(issueCollector: IssueCollector)
  private fun IncludedWorld.collectIncludesRecursively(
    set: MutableSet<IncludedWorld>,
  ) {
    if (!set.add(this)) return // Duplicate.

    for (include in world.items.filterIsInstance<IoInclude>()) {
      val packageName = include.path.packageName ?: packageName
      val lookupPath = include.path.copy(
        packageName = packageName,
      )

      val world = getWorldOrNull(lookupPath)

      if (world == null) {
        issueCollector.report(
          Issue(
            "Unable to find world $lookupPath included by ${this@collectIncludesRecursively}",
            include.location,
          ),
        )
      } else {
        IncludedWorld(
          packageName = packageName,
          world = world,
        ).collectIncludesRecursively(
          set = set,
        )
      }
    }
  }

  /**
   * Wit automatically imports every transitively-reachable interface (via 'import', 'export', and
   * 'use' statements), unless it's explicitly imported or exported already. This returns the set of
   * such interfaces.
   */
  private fun collectImplicitImports(
    includedWorlds: Set<IncludedWorld>,
  ): Set<IrExternalApi> {
    val explicitApis = mutableSetOf<ServiceName>()
    val queue = ArrayDeque<IrExternalApi>()
    for (includedWorld in includedWorlds) {
      context(includedWorld.context) {
        for (ioUse in includedWorld.world.items.filterIsInstance<IoUse>()) {
          queue += IrExternalApi(
            location = ioUse.location,
            serviceName = ioUse.path.usePathToIr(),
          )
        }

        for (api in includedWorld.world.exports + includedWorld.world.imports) {
          val serviceName = api.serviceName ?: continue

          queue += IrExternalApi(
            location = api.location,
            serviceName = serviceName,
          )

          if (api !is IoExternalApi || api.plainName == null) {
            explicitApis += serviceName
          }
        }
      }
    }

    return buildSet {
      val visited = mutableSetOf<ServiceName>()
      while (true) {
        val externalApi = queue.removeFirstOrNull() ?: break

        // Only visit each service once.
        if (!visited.add(externalApi.serviceName)) {
          continue
        }

        // Add an explicit import if there isn't already an explicit import or export.
        if (externalApi.serviceName !in explicitApis) {
          add(externalApi)
        }

        // Traverse use statements from here. If we see a 'use' for something that isn't an
        // interface, skip it because that issue will be reported elsewhere.
        val ioInterface = ioSymbolTable[externalApi.serviceName] as? IoInterface ?: continue
        context(Context(externalApi.serviceName)) {
          for (ioUse in ioInterface.items.filterIsInstance<IoUse>()) {
            queue += IrExternalApi(
              location = ioUse.location,
              serviceName = ioUse.path.usePathToIr(),
            )
          }
        }
      }
    }
  }

  /** Returns the service referenced by this API. */
  context(context: Context)
  private val IoWorld.Api.serviceName: ServiceName?
    get() = when (this) {
      is IoFunction -> null
      is IoExternalApi -> path.usePathToIr()
      is IoInterface -> ServiceName(context.serviceName.packageName, name)
    }

  internal fun getWorldOrNull(path: UsePath): IoWorld? {
    val witPackage = ioSymbolTable[path.packageName] ?: return null
    return witPackage.items
      .filterIsInstance<IoWorld>()
      .singleOrNull { it.name == path.name }
  }

  internal class Context(
    val serviceName: ServiceName,
  ) {
    override fun toString() = serviceName.toString()
  }

  private data class IncludedWorld(
    val packageName: PackageName,
    val world: IoWorld,
  ) {
    val context: Context
      get() = Context(ServiceName(packageName, world.name))

    override fun toString() = context.toString()
  }
}

private val IoWitPackage.items: List<IoWitFile.Item>
  get() = when (this) {
    is IoToplevelWitPackage -> files.flatMap { it.items }
    is IoInlinePackage -> declarations
  }

/** Returns true if this interface declares functions to be imported or exported. */
private fun IoInterface.declaresApis(): Boolean =
  items.any { it is IoFunction || it is IoResource }
