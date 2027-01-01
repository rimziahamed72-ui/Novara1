package com.example.engine

import com.example.ai.AgentPlan
import com.example.ai.AgentStep

object OfflineCommandEngine {

    /**
     * Parses direct local commands without requiring network or cloud AI.
     * Returns an executable AgentPlan when the instruction matches a supported local action.
     */
    fun tryParseLocalPlan(rawInput: String): AgentPlan? {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // Drawing commands
        if (lower.startsWith("draw ") || lower.contains("draw a circle") ||
            lower.contains("draw rectangle") || lower.contains("draw flowchart") ||
            lower.contains("draw diagram") || lower.contains("draw star")
        ) {
            val shape = when {
                lower.contains("circle") || lower.contains("ring") -> "CIRCLE"
                lower.contains("square") || lower.contains("rect") || lower.contains("box") -> "RECTANGLE"
                lower.contains("triangle") -> "TRIANGLE"
                lower.contains("flowchart") || lower.contains("diagram") -> "FLOWCHART"
                lower.contains("star") -> "STAR"
                else -> "CIRCLE"
            }
            return AgentPlan(
                goal = text,
                understanding = "Draw a $shape on the local Novara drawing canvas (offline).",
                screenSummary = "Novara Drawing Workspace",
                steps = listOf(
                    AgentStep(
                        index = 1,
                        actionType = "DRAW",
                        target = shape,
                        value = shape,
                        explanation = "Animate cursor and render $shape on the local canvas.",
                        verificationCriteria = "Shape stroke added to drawing history.",
                        targetX = 0.5f,
                        targetY = 0.5f
                    )
                ),
                finalResponse = "Opened Drawing Canvas and rendered a $shape locally.",
                providerUsed = "Local Offline Command Engine",
                isOffline = true
            )
        }

        // Open website commands
        if (lower.startsWith("open http") || lower.startsWith("visit ") || lower.contains("open website") ||
            lower.matches(Regex("^open\\s+[a-z0-9-]+\\.[a-z]{2,}.*$"))
        ) {
            val candidate = text
                .replaceFirst(Regex("^(?:open\\s+website|visit|open)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
                .split(" ")
                .firstOrNull()
                .orEmpty()
            if (candidate.isBlank()) return null
            val url = if (candidate.startsWith("http://", ignoreCase = true) || candidate.startsWith("https://", ignoreCase = true)) {
                candidate
            } else {
                "https://$candidate"
            }
            return AgentPlan(
                goal = text,
                understanding = "Open $url using the Android browser intent (offline parser).",
                screenSummary = "External browser handoff",
                steps = listOf(
                    AgentStep(
                        index = 1,
                        actionType = "OPEN_URL",
                        target = url,
                        value = url,
                        explanation = "Launch default browser at $url.",
                        verificationCriteria = "Browser intent dispatched.",
                        targetX = 0.5f,
                        targetY = 0.14f
                    )
                ),
                finalResponse = "Dispatched browser intent for $url.",
                providerUsed = "Local Offline Command Engine",
                isOffline = true
            )
        }

        // Launch app / search common apps
        val appMappings = listOf(
            "youtube" to "com.google.android.youtube",
            "chrome" to "com.android.chrome",
            "camera" to "camera",
            "settings" to "android.settings",
            "maps" to "com.google.android.apps.maps",
            "calculator" to "calculator",
            "calendar" to "calendar",
            "clock" to "clock",
            "gmail" to "com.google.android.gm"
        )
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            for ((keyword, pkgHint) in appMappings) {
                if (lower.contains(keyword)) {
                    val searchForIdx = lower.indexOf("search for ")
                    val searchIdx = lower.indexOf("search ")
                    val searchQuery = when {
                        searchForIdx >= 0 -> text.substring(searchForIdx + "search for ".length).trim()
                        searchIdx >= 0 -> text.substring(searchIdx + "search ".length).trim()
                        else -> ""
                    }

                    val steps = mutableListOf(
                        AgentStep(
                            index = 1,
                            actionType = "LAUNCH_APP",
                            target = keyword.replaceFirstChar { it.uppercase() },
                            value = pkgHint,
                            explanation = "Open $keyword on this Android device.",
                            verificationCriteria = "$keyword intent launched.",
                            targetX = 0.5f,
                            targetY = 0.4f
                        )
                    )
                    if (searchQuery.isNotBlank()) {
                        steps.add(
                            AgentStep(
                                index = 2,
                                actionType = "WAIT",
                                target = keyword,
                                value = "1200",
                                explanation = "Wait for $keyword interface to settle.",
                                targetX = 0.5f,
                                targetY = 0.4f
                            )
                        )
                        steps.add(
                            AgentStep(
                                index = 3,
                                actionType = "TYPE",
                                target = "search",
                                value = searchQuery,
                                explanation = "Enter search query \"$searchQuery\" into focused field (requires AccessibilityService).",
                                targetX = 0.5f,
                                targetY = 0.12f
                            )
                        )
                    }
                    return AgentPlan(
                        goal = text,
                        understanding = "Launch $keyword locally${if (searchQuery.isNotBlank()) " and search for \"$searchQuery\"" else ""}.",
                        screenSummary = "Android app launcher",
                        steps = steps,
                        finalResponse = "Prepared local action plan for $keyword.",
                        providerUsed = "Local Offline Command Engine",
                        isOffline = true
                    )
                }
            }
        }

        // Capture / UI inspect
        if (lower.contains("capture screen") || lower.contains("screenshot") || lower.contains("read screen")) {
            return AgentPlan(
                goal = text,
                understanding = "Inspect visible screen state locally.",
                screenSummary = "Live screen awareness",
                steps = listOf(
                    AgentStep(
                        index = 1,
                        actionType = if (lower.contains("read")) "READ_UI" else "CAPTURE_SCREEN",
                        target = "Current Screen",
                        explanation = "Trigger screen awareness capture / accessibility UI tree read.",
                        verificationCriteria = "Snapshot updated."
                    )
                ),
                finalResponse = "Triggered screen inspection.",
                providerUsed = "Local Offline Command Engine",
                isOffline = true
            )
        }

        // Back / Home navigation
        if (lower == "go back" || lower == "back") {
            return AgentPlan(
                goal = text,
                understanding = "Navigate back using Android AccessibilityService.",
                screenSummary = "System navigation",
                steps = listOf(
                    AgentStep(1, "BACK", "System Back", explanation = "Execute global back action.")
                ),
                finalResponse = "Requested Back navigation.",
                providerUsed = "Local Offline Command Engine",
                isOffline = true
            )
        }
        if (lower == "go home" || lower == "home screen") {
            return AgentPlan(
                goal = text,
                understanding = "Navigate to Home using Android AccessibilityService.",
                screenSummary = "System navigation",
                steps = listOf(
                    AgentStep(1, "HOME", "System Home", explanation = "Execute global home action.")
                ),
                finalResponse = "Requested Home navigation.",
                providerUsed = "Local Offline Command Engine",
                isOffline = true
            )
        }

        return null
    }
}
