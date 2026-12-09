package dev.wasmo.brevity.integration

import wit.wasmo.testing.StringMap

class RealStringMap(
  private val map: Map<String, String>,
) : StringMap() {
  override fun get(name: String) = map[name]
  override fun keys() = map.keys.toList()
}
