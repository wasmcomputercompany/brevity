package dev.wasmo.brevity

data class Quad<A, B, C, D>(
  val a: A,
  val b: B,
  val c: C,
  val d: D,
) {
  override fun toString() = "($a, $b, $c, $d)"
}
