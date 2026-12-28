package com.focusguard.app.domain

enum class SimpleEventType {
    RESUMED,
    PAUSED,
    STOPPED,
    SCREEN_OFF
}

data class SimpleUsageEvent(
    val packageName: String,
    val className: String,
    val type: SimpleEventType,
    val timestamp: Long
)

/**
 * Pure-Kotlin per-activity foreground state machine.
 * Reconstructs which app is genuinely active right now so returning from Recents,
 * cancelling a swipe-up gesture, or switching between activities inside a blocked app
 * never gets confused by stale launcher RESUMED events.
 */
object ForegroundResolver {
    private val ignoredSystemPackages = setOf("com.android.systemui")

    fun resolve(events: List<SimpleUsageEvent>, fallbackPkg: String? = null): String? {
        // Map of "package/class" -> resume timestamp
        val activeActivities = LinkedHashMap<String, Pair<String, Long>>()

        for (event in events) {
            if (event.packageName in ignoredSystemPackages) continue
            val key = "${event.packageName}/${event.className}"

            when (event.type) {
                SimpleEventType.RESUMED -> {
                    activeActivities[key] = event.packageName to event.timestamp
                }
                SimpleEventType.PAUSED,
                SimpleEventType.STOPPED -> {
                    val existing = activeActivities[key]
                    if (existing != null && event.timestamp >= existing.second) {
                        activeActivities.remove(key)
                    } else if (existing == null && event.className.isBlank()) {
                        // Fallback if className missing: clear entries for this package at or before timestamp
                        activeActivities.entries.removeAll { (_, v) ->
                            v.first == event.packageName && event.timestamp >= v.second
                        }
                    }
                }
                SimpleEventType.SCREEN_OFF -> {
                    activeActivities.clear()
                }
            }
        }

        if (activeActivities.isNotEmpty()) {
            return activeActivities.values.maxByOrNull { it.second }?.first
        }

        // Mid-transition (e.g. Recents animation between pause & resume): keep fallback
        // unless the very last event was SCREEN_OFF.
        val lastEvent = events.lastOrNull()
        return if (lastEvent?.type == SimpleEventType.SCREEN_OFF) null else fallbackPkg
    }
}
