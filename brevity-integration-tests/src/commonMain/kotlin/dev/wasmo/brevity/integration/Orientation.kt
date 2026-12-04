package dev.wasmo.brevity.integration

/**
 * Note that we don't yet attempt to support guest-to-guest, because our implementation
 * strategy requires the host always holds all state.
 */
enum class Orientation {
  HostToGuest,
  GuestToHost,
  HostToHost,
}
