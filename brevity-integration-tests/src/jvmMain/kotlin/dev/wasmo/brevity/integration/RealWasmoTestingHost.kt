package dev.wasmo.brevity.integration

import wit.wasmo.testing.WasmoTesting

class RealWasmoTestingHost : WasmoTesting.Host {
  override val importMappedExceptions = RealImportMappedExceptions()
}
