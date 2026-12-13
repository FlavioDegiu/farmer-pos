package com.farmerpos.app.reliability

// Process-local, bounded samples, no order IDs or payloads.
internal object OperationMetrics {
    private const val CAPACITY = 256
    private data class Stats(var count: Long = 0, var failures: Long = 0, var max: Long = 0,
                             val recent: java.util.ArrayDeque<Long> = java.util.ArrayDeque())
    private val stats = linkedMapOf<String, Stats>()
    @Synchronized fun record(operation: String, millis: Long, ok: Boolean) {
        val s = stats.getOrPut(operation) { Stats() }
        s.count++; if (!ok) s.failures++
        s.max = maxOf(s.max, millis)
        if (s.recent.size == CAPACITY) s.recent.removeFirst()
        s.recent.addLast(millis)
    }
    @Synchronized fun report(): String {
        if (stats.isEmpty()) return "Nessuna misurazione disponibile."
        return stats.entries.joinToString("\n\n") { (name, s) ->
            val sorted = s.recent.sorted()
            val p95 = sorted[(sorted.size * 95 + 99) / 100 - 1]
            "$name: ${s.count} operazioni, ${s.failures} errori\np95 recente: $p95 ms; max sessione: ${s.max} ms (n=${sorted.size})"
        }
    }
}
