package org.scamshield.core

/** Process-memory only; use a monotonic clock. Unknown, expired and clock-reset grants fail closed. */
class ExpiringGrantRegistry(private val now: () -> Long, private val lifetimeMs: Long = 15 * 60 * 1000L) {
    private val issued = mutableMapOf<String, Long>()
    init { require(lifetimeMs in 1..(15 * 60 * 1000L)) }
    @Synchronized fun register(id: String) { require(id.isNotBlank() && id.length <= 2048); issued[id] = now() }
    @Synchronized fun allows(id: String): Boolean = issued[id]?.let { val age = now() - it; age >= 0 && age < lifetimeMs } == true
    @Synchronized fun remove(id: String) { issued.remove(id) }
    @Synchronized fun keys(): List<String> = issued.keys.toList()
    @Synchronized fun clear() { issued.clear() }
}
