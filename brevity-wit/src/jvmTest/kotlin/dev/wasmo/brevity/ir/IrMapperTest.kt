package dev.wasmo.brevity.ir

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.wasmo.brevity.FunctionName
import dev.wasmo.brevity.FunctionNameConstructor
import dev.wasmo.brevity.FunctionNameInterface
import dev.wasmo.brevity.FunctionNameMethod
import dev.wasmo.brevity.FunctionNameStatic
import dev.wasmo.brevity.Identifier
import dev.wasmo.brevity.Issue
import dev.wasmo.brevity.IssueCollector
import dev.wasmo.brevity.Location
import dev.wasmo.brevity.Orientation
import dev.wasmo.brevity.ServiceName
import dev.wasmo.brevity.TypeName
import dev.wasmo.brevity.TypeName.Stream.Cardinality
import dev.wasmo.brevity.collectIssues
import dev.wasmo.brevity.collectNoIssuesOrThrow
import dev.wasmo.brevity.io.IoToplevelWitPackage
import dev.wasmo.brevity.io.IoTypeName
import dev.wasmo.brevity.io.IoTypeNameDeclared
import dev.wasmo.brevity.io.IrMapper
import dev.wasmo.brevity.io.toServiceName
import dev.wasmo.brevity.io.toUsePath
import dev.wasmo.brevity.io.toWitFile
import dev.wasmo.brevity.toPackageName
import kotlin.test.Test

class IrMapperTest {
  @Test
  fun `find local symbols`(): Unit = collectNoIssuesOrThrow {
    val clockLocation = Location("clock.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:clocks".toPackageName(),
        files = listOf(
          """
          |package wasi:clocks;
          |
          |interface wall-clock {
          |    record datetime {
          |        seconds: u64,
          |    }
          |}
          """.trimMargin().toWitFile(clockLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)

    assertThat(
      irMapper.getType(
        serviceName = "wasi:clocks/wall-clock",
        typeName = IoTypeNameDeclared("datetime"),
      ),
    ).isEqualTo(
      TypeNameDeclared(
        serviceName = "wasi:clocks/wall-clock",
        typeName = "datetime",
      ),
    )

    collectIssues {
      assertThat(
        irMapper.getType(
          serviceName = "wasi:clocks/wall-clock",
          typeName = IoTypeNameDeclared("instant"),
          location = Location("clock.wit", 5, 6),
        ),
      ).isEqualTo(null)

      assertThat(issues).containsExactly(
        Issue(
          "unable to find instant in wasi:clocks/wall-clock",
          Location("clock.wit", 5, 6),
        ),
      )
    }
    collectIssues {
      assertThat(
        irMapper.getType(
          serviceName = "wasi:clocks/wall-clock",
          typeName = IoTypeNameDeclared("DATETIME"),
          location = Location("clock.wit", 5, 6),
        ),
      ).isEqualTo(null)

      assertThat(issues).containsExactly(
        Issue(
          "unable to find DATETIME in wasi:clocks/wall-clock, maybe you meant datetime at clock.wit:4:5",
          Location("clock.wit", 5, 6),
        ),
      )
    }
  }

  @Test
  fun `find local symbols with bad package references`(): Unit = collectNoIssuesOrThrow {
    val clockLocation = Location("clock.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:clocks".toPackageName(),
        files = listOf(
          """
          |package wasi:clocks;
          |
          |interface wall-clock {
          |    record datetime {
          |        seconds: u64,
          |    }
          |}
          """.trimMargin().toWitFile(clockLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)

    assertThat(
      irMapper.getType(
        serviceName = "wasi:clocks/wall-clock",
        typeName = IoTypeNameDeclared("datetime"),
      ),
    ).isEqualTo(
      TypeNameDeclared(
        serviceName = "wasi:clocks/wall-clock",
        typeName = "datetime",
      ),
    )

    collectIssues {
      assertThat(
        irMapper.getType(
          serviceName = "wasi:clucks/wall-clock",
          typeName = IoTypeNameDeclared("datetime"),
          location = Location("clock.wit", 5, 6),
        ),
      ).isEqualTo(null)

      assertThat(issues).containsExactly(
        Issue(
          "unable to find datetime in wasi:clucks/wall-clock, no package found by that name",
          Location("clock.wit", 5, 6),
        ),
      )
    }

    collectIssues {
      assertThat(
        irMapper.getType(
          serviceName = "wasi:CLOCKS/wall-clock",
          typeName = IoTypeNameDeclared("datetime"),
          location = Location("clock.wit", 5, 6),
        ),
      ).isEqualTo(null)

      assertThat(issues).containsExactly(
        Issue(
          "unable to find datetime in wasi:CLOCKS/wall-clock, no package found by that name, maybe you meant wasi:clocks",
          Location("clock.wit", 5, 6),
        ),
      )
    }
  }

  @Test
  fun `find local symbols with bad service references`(): Unit = collectNoIssuesOrThrow {
    val clockLocation = Location("clock.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:clocks".toPackageName(),
        files = listOf(
          """
          |package wasi:clocks;
          |
          |interface wall-clock {
          |    record datetime {
          |        seconds: u64,
          |    }
          |}
          """.trimMargin().toWitFile(clockLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)

    collectIssues {
      assertThat(
        irMapper.getType(
          serviceName = "wasi:clocks/wall-cluck",
          typeName = IoTypeNameDeclared("datetime"),
          location = Location("clock.wit", 5, 6),
        ),
      ).isEqualTo(null)

      assertThat(issues).containsExactly(
        Issue(
          "unable to find datetime in wasi:clocks/wall-cluck, no service found by that name",
          Location("clock.wit", 5, 6),
        ),
      )
    }

    collectIssues {
      assertThat(
        irMapper.getType(
          serviceName = "wasi:clocks/wall-CLOCK",
          typeName = IoTypeNameDeclared("datetime"),
          location = Location("clock.wit", 5, 6),
        ),
      ).isEqualTo(null)

      assertThat(issues).containsExactly(
        Issue(
          "unable to find datetime in wasi:clocks/wall-CLOCK, no service found by that name, maybe you meant wasi:clocks/wall-clock",
          Location("clock.wit", 5, 6),
        ),
      )
    }
  }

  @Test
  fun `find symbols across packages with use`() = collectNoIssuesOrThrow {
    val stdioLocation = Location("stdio.wit")
    val streamsLocation = Location("streams.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:cli".toPackageName(),
        files = listOf(
          """
          |package wasi:cli;
          |interface stdin {
          |  use wasi:io/streams@0.2.12.{input-stream};
          |
          |  get-stdin: func() -> input-stream;
          |}
          """.trimMargin().toWitFile(stdioLocation),
        ),
      ),
      IoToplevelWitPackage(
        packageName = "wasi:io@0.2.12".toPackageName(),
        files = listOf(
          """
          |package wasi:io@0.2.12;
          |
          |interface streams {
          |    resource input-stream {
          |        read: func(len: u64) -> result;
          |    }
          |}
          """.trimMargin().toWitFile(streamsLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)

    assertThat(
      irMapper.getType(
        serviceName = "wasi:cli/stdin",
        typeName = IoTypeNameDeclared("input-stream"),
      ),
    ).isEqualTo(
      TypeNameDeclared(
        serviceName = "wasi:io/streams@0.2.12",
        typeName = "input-stream",
      ),
    )
  }

  @Test
  fun `find symbols across inline packages with use`() = collectNoIssuesOrThrow {
    val stdioLocation = Location("stdio.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:cli".toPackageName(),
        files = listOf(
          """
          |package wasi:cli;
          |
          |interface stdin {
          |  use wasi:io/streams@0.2.12.{input-stream};
          |
          |  get-stdin: func() -> input-stream;
          |}
          |
          |package wasi:io@0.2.12 {
          |  interface streams {
          |    resource input-stream {
          |        read: func(len: u64) -> result;
          |    }
          |  }
          |}
          """.trimMargin().toWitFile(stdioLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)

    assertThat(
      irMapper.getType(
        serviceName = "wasi:cli/stdin",
        typeName = IoTypeNameDeclared("input-stream"),
      ),
    ).isEqualTo(
      TypeNameDeclared(
        serviceName = "wasi:io/streams@0.2.12",
        typeName = "input-stream",
      ),
    )
  }

  @Test
  fun `find symbols across services with use`() = collectNoIssuesOrThrow {
    val stdioLocation = Location("stdio.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:cli".toPackageName(),
        files = listOf(
          """
          |package wasi:cli;
          |
          |world stdin {
          |  use streams.{input-stream};
          |
          |  export get-stdin: func() -> input-stream;
          |}
          |
          |interface streams {
          |    resource input-stream {
          |        read: func(len: u64) -> result;
          |    }
          |}
          """.trimMargin().toWitFile(stdioLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)

    assertThat(
      irMapper.getType(
        serviceName = "wasi:cli/stdin",
        typeName = IoTypeNameDeclared("input-stream"),
      ),
    ).isEqualTo(
      TypeNameDeclared(
        serviceName = "wasi:cli/streams",
        typeName = "input-stream",
      ),
    )
  }

  @Test
  fun `imports across packages`() = collectNoIssuesOrThrow {
    val commandLocation = Location("command.wit")
    val importsLocation = Location("imports.wit")
    val worldLocation = Location("world.wit")
    val monotonicClockLocation = Location("monotonic-clock.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:cli@0.3.0".toPackageName(),
        files = listOf(
          """
          |package wasi:cli@0.3.0;
          |
          |world command {
          |  include imports;
          |}
          """.trimMargin().toWitFile(commandLocation),
          """
          |package wasi:cli@0.3.0;
          |
          |world imports {
          |  include wasi:clocks/imports@0.3.0;
          |}
          """.trimMargin().toWitFile(importsLocation),
        ),
      ),
      IoToplevelWitPackage(
        packageName = "wasi:clocks@0.3.0".toPackageName(),
        files = listOf(
          """
          |package wasi:clocks@0.3.0;
          |
          |world imports {
          |  import monotonic-clock;
          |}
          """.trimMargin().toWitFile(worldLocation),
          """
          |package wasi:clocks@0.3.0;
          |
          |interface monotonic-clock {
          |  now: func() -> s64;
          |}
          """.trimMargin().toWitFile(monotonicClockLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)
    val irPackages = irMapper.map()

    assertThat(irPackages).containsExactly(
      IrWitPackage(
        packageName = "wasi:cli@0.3.0".toPackageName(),
        services = listOf(
          IrWorld(
            location = commandLocation.at(3, 1),
            serviceName = "wasi:cli/command@0.3.0",
            imports = listOf(
              IrExternalApi(
                location = worldLocation.at(4, 3),
                serviceName = ServiceName("wasi:clocks@0.3.0", "monotonic-clock"),
              ),
            ),
          ),
          IrWorld(
            location = importsLocation.at(3, 1),
            serviceName = "wasi:cli/imports@0.3.0",
            imports = listOf(
              IrExternalApi(
                location = worldLocation.at(4, 3),
                serviceName = ServiceName("wasi:clocks@0.3.0", "monotonic-clock"),
              ),
            ),
          ),
        ),
      ),
      IrWitPackage(
        packageName = "wasi:clocks@0.3.0".toPackageName(),
        services = listOf(
          IrWorld(
            location = worldLocation.at(3, 1),
            serviceName = "wasi:clocks/imports@0.3.0",
            imports = listOf(
              IrExternalApi(
                location = worldLocation.at(4, 3),
                serviceName = "wasi:clocks/monotonic-clock@0.3.0".toServiceName(),
              ),
            ),
          ),
          IrInterface(
            location = monotonicClockLocation.at(3, 1),
            serviceName = "wasi:clocks/monotonic-clock@0.3.0",
            items = listOf(
              IrFunction(
                location = monotonicClockLocation.at(4, 3),
                returnType = TypeName.S64,
                functionName = FunctionNameInterface(
                  serviceName = "wasi:clocks/monotonic-clock@0.3.0",
                  name = "now",
                ),
              ),
            ),
          ),
        ),
      ),
    )
  }

  @Test
  fun `imports failure scenarios`() {
    val commandLocation = Location("command.wit")
    val worldLocation = Location("world.wit")
    val ioPackages = collectNoIssuesOrThrow {
      listOf(
        IoToplevelWitPackage(
          packageName = "wasi:cli@0.3.0".toPackageName(),
          files = listOf(
            """
          |package wasi:cli@0.3.0;
          |
          |world command {
          |  import wasi:clocks/clocks-world@0.3.0;      // world, not interface
          |  import wasi:clocks/monotonic-CLOCK@0.3.0;   // casing issue in service name
          |  import wasi:clocks/polytonic-clock@0.3.0;   // no such service
          |  import wasi:CLOCKS/polytonic-clock@0.3.0;   // casing issue, but also no such service
          |  import wasi:clucks/monotonic-cluck@0.3.0;   // complete whiff
          |}
          """.trimMargin().toWitFile(commandLocation),
          ),
        ),
        IoToplevelWitPackage(
          packageName = "wasi:clocks@0.3.0".toPackageName(),
          files = listOf(
            """
            |package wasi:clocks@0.3.0;
            |
            |world clocks-world {
            |}
            |
            |interface monotonic-clock {
            |  now: func() -> s64;
            |}
            """.trimMargin().toWitFile(worldLocation),
          ),
        ),
      )
    }
    val irMapper = IrMapper(ioPackages)
    var (_, issues) = collectIssues { irMapper.map() }

    assertThat(issues).containsExactlyInAnyOrder(
      Issue(
        "unable to find external interface wasi:clocks/clocks-world@0.3.0, I found it but it's a world, not an interface",
        commandLocation.at(4, 3),
        commandLocation.at(3, 1),
      ),
      Issue(
        "unable to find external interface wasi:clocks/monotonic-CLOCK@0.3.0, maybe you meant wasi:clocks/monotonic-clock@0.3.0",
        commandLocation.at(5, 3),
        commandLocation.at(3, 1),
      ),
      Issue(
        "unable to find external interface wasi:clocks/polytonic-clock@0.3.0, no such service in wasi:clocks@0.3.0",
        commandLocation.at(6, 3),
        commandLocation.at(3, 1),
      ),
      Issue(
        "unable to find external interface wasi:CLOCKS/polytonic-clock@0.3.0, maybe you meant wasi:clocks@0.3.0 but there is no such service there either",
        commandLocation.at(7, 3),
        commandLocation.at(3, 1),
      ),
      Issue(
        "unable to find external interface wasi:clucks/monotonic-cluck@0.3.0, no such package",
        commandLocation.at(8, 3),
        commandLocation.at(3, 1),
      ),
    )
  }

  @Test
  fun `imports across inline packages`() = collectNoIssuesOrThrow {
    val commandLocation = Location("command.wit")
    val importsLocation = Location("imports.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:cli@0.3.0".toPackageName(),
        files = listOf(
          """
          |package wasi:cli@0.3.0;
          |
          |world command {
          |  include imports;
          |}
          """.trimMargin().toWitFile(commandLocation),
          """
          |package wasi:cli@0.3.0;
          |
          |world imports {
          |  include wasi:clocks/imports@0.3.0;
          |}
          |
          |package wasi:clocks@0.3.0 {
          |  world imports {
          |    import monotonic-clock;
          |  }
          |  interface monotonic-clock {
          |    now: func() -> s64;
          |  }
          |}
          """.trimMargin().toWitFile(importsLocation),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)
    val irPackages = irMapper.map()

    assertThat(irPackages).containsExactly(
      IrWitPackage(
        packageName = "wasi:cli@0.3.0".toPackageName(),
        services = listOf(
          IrWorld(
            location = commandLocation.at(3, 1),
            serviceName = "wasi:cli/command@0.3.0",
            imports = listOf(
              IrExternalApi(
                location = importsLocation.at(9, 5),
                serviceName = ServiceName("wasi:clocks@0.3.0", "monotonic-clock"),
              ),
            ),
          ),
          IrWorld(
            location = importsLocation.at(3, 1),
            serviceName = "wasi:cli/imports@0.3.0",
            imports = listOf(
              IrExternalApi(
                location = importsLocation.at(9, 5),
                serviceName = ServiceName("wasi:clocks@0.3.0", "monotonic-clock"),
              ),
            ),
          ),
        ),
      ),
      IrWitPackage(
        packageName = "wasi:clocks@0.3.0".toPackageName(),
        services = listOf(
          IrWorld(
            location = importsLocation.at(8, 3),
            serviceName = "wasi:clocks/imports@0.3.0",
            imports = listOf(
              IrExternalApi(
                location = importsLocation.at(9, 5),
                serviceName = "wasi:clocks/monotonic-clock@0.3.0".toServiceName(),
              ),
            ),
          ),
          IrInterface(
            location = importsLocation.at(11, 3),
            serviceName = "wasi:clocks/monotonic-clock@0.3.0",
            items = listOf(
              IrFunction(
                location = importsLocation.at(12, 5),
                returnType = TypeName.S64,
                functionName = FunctionNameInterface(
                  serviceName = "wasi:clocks/monotonic-clock@0.3.0",
                  name = "now",
                ),
              ),
            ),
          ),
        ),
      ),
    )
  }

  @Test
  fun `inline interface is flattened`() = collectNoIssuesOrThrow {
    val location = Location("world.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "local:demo".toPackageName(),
        files = listOf(
          """
          |package local:demo;
          |
          |world your-world {
          |    import out-of-line: interface {
          |        the-function: func();
          |    }
          |}
          """.trimMargin().toWitFile(location),
        ),
      ),
    )
    val irMapper = IrMapper(ioPackages)
    val irPackages = irMapper.map()

    assertThat(irPackages).containsExactly(
      IrWitPackage(
        packageName = "local:demo".toPackageName(),
        services = listOf(
          IrInterface(
            location = location.at(4, 5),
            serviceName = "local:demo/out-of-line",
            items = listOf(
              IrFunction(
                location = location.at(5, 9),
                functionName = FunctionNameInterface(
                  serviceName = "local:demo/out-of-line",
                  name = "the-function",
                ),
              ),
            ),
          ),
          IrWorld(
            location = location.at(3, 1),
            serviceName = "local:demo/your-world",
            imports = listOf(
              IrExternalApi(
                location = location.at(4, 5),
                packageName = "local:demo",
                serviceName = "out-of-line",
                plainName = "out-of-line",
              ),
            ),
          ),
        ),
      ),
    )
  }

  @Test
  fun `find symbols in same package with use`() = collectNoIssuesOrThrow {
    val timezoneLocation = Location("timezone.wit")
    val wallClockLocation = Location("wall-clock.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:clocks@0.2.12".toPackageName(),
        files = listOf(
          """
          |interface timezone {
          |    use wall-clock.{datetime};
          |
          |    display: func(when: datetime);
          |}
          """.trimMargin().toWitFile(timezoneLocation),
          """
          |package wasi:io@0.2.12;
          |
          |interface wall-clock {
          |    record datetime {
          |        seconds: u64,
          |        nanoseconds: u32,
          |    }
          |}
          """.trimMargin().toWitFile(wallClockLocation),
        ),
      ),
    )

    val irMapper = IrMapper(ioPackages)

    assertThat(
      irMapper.getType(
        serviceName = "wasi:clocks/timezone@0.2.12",
        typeName = IoTypeNameDeclared("datetime"),
      ),
    ).isEqualTo(
      TypeNameDeclared(
        serviceName = "wasi:clocks/wall-clock@0.2.12",
        typeName = "datetime",
      ),
    )
  }

  @Test
  fun `get world`() = collectNoIssuesOrThrow {
    val worldLocation = Location("world.wit")
    val commandLocation = Location("command.wit")
    val wasiCli = IoToplevelWitPackage(
      packageName = "wasi:cli@0.2.12".toPackageName(),
      files = listOf(
        """
        |package wasi:cli@0.2.12;
        |
        |world command {
        |}
        """.trimMargin().toWitFile(commandLocation),
      ),
    )
    val wasiIo = IoToplevelWitPackage(
      packageName = "wasi:io@0.2.12".toPackageName(),
      files = listOf(
        """
        |package wasi:io@0.2.12;
        |
        |world imports {
        |}
        """.trimMargin().toWitFile(worldLocation),
      ),
    )

    val irMapper = IrMapper(listOf(wasiCli, wasiIo))

    assertThat(irMapper.getWorldOrNull("wasi:io/imports@0.2.12".toUsePath()))
      .isEqualTo(wasiIo.files.single().items.single())

    assertThat(irMapper.getWorldOrNull("wasi:cli/command@0.2.12".toUsePath()))
      .isEqualTo(wasiCli.files.single().items.single())

    assertThat(irMapper.getWorldOrNull("wasi:cli/command".toUsePath())).isNull()
  }

  @Test
  fun `interface function abi names`() = collectNoIssuesOrThrow {
    val systemClockLocation = Location("system-clock.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:clocks@0.3.0".toPackageName(),
        files = listOf(
          """
          |package wasi:clocks@0.3.0;
          |
          |interface system-clock {
          |  now: func() -> u64;
          |}
          """.trimMargin().toWitFile(systemClockLocation),
        ),
      ),
    )

    val irPackage = IrMapper(ioPackages).map().single()
    val irInterface = irPackage.services.single() as IrInterface
    val irFunction = irInterface.items.single() as IrFunction
    assertThat(irFunction.functionName).isEqualTo(
      FunctionNameInterface(
        serviceName = "wasi:clocks/system-clock@0.3.0",
        name = "now",
      ),
    )
    assertThat(irFunction.functionName.abiName).isEqualTo("now")
  }

  @Test
  fun `resource function abi names`() = collectNoIssuesOrThrow {
    val typesLocation = Location("types.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:http@0.3.0".toPackageName(),
        files = listOf(
          """
          |package wasi:http@0.3.0;
          |
          |interface types {
          |  resource fields {
          |    constructor();
          |    from-list: static func(entries: list<tuple<string,list<u8>>>) -> fields;
          |    has: func(name: string) -> bool;
          |    clone: func() -> fields;
          |  }
          |}
          """.trimMargin().toWitFile(typesLocation),
        ),
      ),
    )

    val irPackage = IrMapper(ioPackages).map().single()
    val irInterface = irPackage.services.single() as IrInterface
    val irResource = irInterface.items.single() as IrResource
    assertThat(irResource.functions.map { it.functionName }).containsExactly(
      FunctionNameConstructor(
        serviceName = "wasi:http/types@0.3.0",
        name = "fields",
      ),
      FunctionNameStatic(
        serviceName = "wasi:http/types@0.3.0",
        name = "from-list",
        resourceName = "fields",
      ),
      FunctionNameMethod(
        serviceName = "wasi:http/types@0.3.0",
        name = "has",
        resourceName = "fields",
      ),
      FunctionNameMethod(
        serviceName = "wasi:http/types@0.3.0",
        name = "clone",
        resourceName = "fields",
      ),
    )
  }

  @Test
  fun `resource constructor default return type`() = collectNoIssuesOrThrow {
    val typesLocation = Location("types.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "wasi:http@0.3.0".toPackageName(),
        files = listOf(
          """
          |package wasi:http@0.3.0;
          |
          |interface types {
          |  resource fields {
          |    constructor();
          |  }
          |}
          """.trimMargin().toWitFile(typesLocation),
        ),
      ),
    )

    val irPackage = IrMapper(ioPackages).map().single()
    val irInterface = irPackage.services.single() as IrInterface
    val irResource = irInterface.items.single() as IrResource
    val irConstructor = irResource.functions.single()
    assertThat(irConstructor.returnType).isEqualTo(irResource.type)
  }

  @Test
  fun `resolve all type codecs`() = collectNoIssuesOrThrow {
    val typesLocation = Location("types.wit")
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "test:types".toPackageName(),
        files = listOf(
          """
          |package test:types;
          |
          |world all-types {
          |    type my-alias = tuple<my-resource, list<my-enum>>;
          |    record my-record {
          |        field: u64,
          |    }
          |    enum my-enum {
          |        red,
          |        blue,
          |    }
          |    flags my-flags {
          |        loaded,
          |        enabled,
          |    }
          |    resource my-resource {
          |        write: func(bytes: list<u8>);
          |    }
          |    variant my-variant {
          |        none,
          |        some(list<my-record>),
          |    }
          |}
          """.trimMargin().toWitFile(typesLocation),
        ),
      ),
    )

    val irMapper = IrMapper(ioPackages)
    val packages = irMapper.map()
    val location = Location("types.wit")

    val serviceName = "test:types/all-types"
    assertThat(packages).containsExactly(
      IrWitPackage(
        packageName = "test:types".toPackageName(),
        services = listOf(
          IrWorld(
            serviceName = "test:types/all-types",
            location = location.at(3, 1),
            types = listOf(
              IrTypeAlias(
                serviceName = serviceName,
                name = "my-alias",
                location = location.at(4, 5),
                target = TypeName.Tuple(
                  types = listOf(
                    TypeNameDeclared(
                      serviceName = serviceName,
                      typeName = "my-resource",
                    ),
                    TypeName.List(
                      TypeNameDeclared(
                        serviceName = serviceName,
                        typeName = "my-enum",
                      ),
                    ),
                  ),
                ),
              ),
              IrRecord(
                serviceName = serviceName,
                name = "my-record",
                location = location.at(5, 5),
                fields = listOf(
                  IrField(
                    location = location.at(6, 9),
                    name = "field",
                    type = TypeName.U64,
                  ),
                ),
              ),
              IrEnum(
                serviceName = serviceName,
                name = "my-enum",
                location = location.at(8, 5),
                cases = listOf(
                  IrCase(
                    location = location.at(9, 9),
                    name = "red",
                  ),
                  IrCase(
                    location = location.at(10, 9),
                    name = "blue",
                  ),
                ),
              ),
              IrFlags(
                serviceName = serviceName,
                name = "my-flags",
                location = location.at(12, 5),
                flags = listOf(
                  IrFlag(
                    location = location.at(13, 9),
                    name = "loaded",
                  ),
                  IrFlag(
                    location = location.at(14, 9),
                    name = "enabled",
                  ),
                ),
              ),
              IrResource(
                serviceName = serviceName,
                name = "my-resource",
                location = location.at(16, 5),
                functions = listOf(
                  IrFunction(
                    location = location.at(17, 9),
                    parameters = listOf(
                      IrParameter(
                        location = location.at(17, 21),
                        name = "bytes",
                        type = TypeName.List(TypeName.U8),
                      ),
                    ),
                    functionName = FunctionNameMethod(
                      serviceName = "test:types/all-types",
                      name = "write",
                      resourceName = "my-resource",
                    ),
                  ),
                ),
              ),
              IrVariant(
                serviceName = serviceName,
                name = "my-variant",
                location = location.at(19, 5),
                cases = listOf(
                  IrCase(
                    location = location.at(20, 9),
                    name = "none",
                  ),
                  IrCase(
                    location = location.at(21, 9),
                    name = "some",
                    type = TypeName.List(
                      TypeNameDeclared(
                        serviceName = "test:types/all-types",
                        typeName = "my-record",
                      ),
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    )
  }

  @Test
  fun `streams and futures`() = collectNoIssuesOrThrow {
    val ioPackages = listOf(
      IoToplevelWitPackage(
        packageName = "test:test".toPackageName(),
        files = listOf(
          """
          |package test:test;
          |
          |world sample {
          |    export foo: func(x: future<future<u32>>, y: u32) -> stream<u8>;
          |    export handler;
          |}
          |
          |interface types {
          |    variant response {
          |        fail,
          |        success(response-body),
          |    }
          |
          |    resource request-body {
          |        content: func() -> stream<u8>;
          |    }
          |
          |    record response-body {
          |        content-type: string,
          |        content: stream<u8>,
          |    }
          |
          |}
          |
          |interface handler {
          |    use types.{request-body, response};
          |    handle: func(request: option<request-body>) -> response;
          |}
          |
          """.trimMargin().toWitFile(Location("test.wit")),
        ),
      ),
    )
    val irPackages = IrMapper(ioPackages).map()
    val worldServiceName = "test:test/sample".toServiceName()

    val irPackage = irPackages.single()
    val irWorld = irPackage.services.filterIsInstance<IrWorld>().single()
    val fooFunctionName = FunctionName.Standard(
      parent = FunctionName.Parent.WorldExport(worldServiceName),
      name = Identifier("foo"),
    )
    assertThat(irWorld.streams).containsExactly(
      IrStream(
        functionName = fooFunctionName,
        orientation = Orientation.Export,
        type = TypeName.Stream(TypeName.U32, Cardinality.Future),
        id = 0,
      ),
      IrStream(
        functionName = fooFunctionName,
        orientation = Orientation.Export,
        type = TypeName.Stream(
          TypeName.Stream(TypeName.U32, Cardinality.Future),
          Cardinality.Future,
        ),
        id = 1,
      ),
      IrStream(
        functionName = fooFunctionName,
        orientation = Orientation.Export,
        type = TypeName.Stream(TypeName.U8, Cardinality.Stream),
        id = 2,
      ),
      IrStream(
        functionName = FunctionName.Standard(
          parent = FunctionName.Parent.Interface("test:test/handler".toServiceName()),
          name = Identifier("handle"),
        ),
        orientation = Orientation.Export,
        type = TypeName.Stream(TypeName.U8, Cardinality.Stream),
        id = 0,
      ),
      IrStream(
        functionName = FunctionName.Standard(
          parent = FunctionName.Parent.Resource(
            TypeName.Declared("test:test/types".toServiceName(), Identifier("request-body")),
          ),
          name = Identifier("content"),
        ),
        orientation = Orientation.Import,
        type = TypeName.Stream(TypeName.U8, Cardinality.Stream),
        id = 0,
      ),
    )
  }

  context(issueCollector: IssueCollector)
  private fun IrMapper.getType(
    serviceName: String,
    typeName: IoTypeName,
    location: Location = Location("file.wit"),
  ): TypeName? {
    context(IrMapper.Context(serviceName.toServiceName())) {
      return typeName.typeNameToIr(location)
    }
  }
}
