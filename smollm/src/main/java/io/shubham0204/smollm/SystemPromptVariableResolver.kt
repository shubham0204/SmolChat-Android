package io.shubham0204.smollm

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class SystemPromptVariableResolver {

    companion object {

        private val regex = Regex("""\{\{(.*?)\}\}""")

        fun resolveVariables(systemPrompt: String): String =
            regex.replace(systemPrompt) { match ->
                val tagName = match.groupValues[1].trim()
                processTag(tagName) ?: match.value
            }

        private fun processTag(tag: String): String? {
            when (tag) {
                "time" -> {
                    return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                }
                "date" -> {
                    return LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                }
                "datetime" -> {
                    return LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                }
            }
            return null
        }
    }
}
