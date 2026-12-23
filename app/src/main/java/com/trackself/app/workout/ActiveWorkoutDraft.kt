package com.trackself.app.workout

internal const val ACTIVE_WORKOUT_DRAFT_VERSION = 1

/** Everything needed to rebuild a workout in progress after Android killed the process. */
data class ActiveWorkoutDraft(
    /** Null for a workout without a template. */
    val templateId: Long?,
    val workoutTitle: String,
    val startedAtMillis: Long,
    val lastActivityAtMillis: Long,
    val hasTemplateStructureChanged: Boolean,
    /** Blocks of the template when the workout started, to find out again what was changed. */
    val initialItems: List<DraftTemplateItem>,
    val blocks: List<DraftBlock>
) {
    val completedSets: Int
        get() = blocks.sumOf { block -> block.sets.count { it.isCompleted } }
}

data class DraftTemplateItem(val blockId: Long, val exerciseId: Long)

data class DraftBlock(
    val blockId: Long,
    val exerciseId: Long,
    val isCardio: Boolean,
    val targetReps: String,
    val restSeconds: Int,
    val note: String,
    val isReplaced: Boolean,
    val sets: List<DraftSet>
)

/**
 * The hints are kept as displayed: a set validated without typing anything is saved with them, so
 * they must not change between the validation and the resume.
 */
data class DraftSet(
    val setNumber: Int,
    val targetReps: String,
    val previousWeight: String,
    val previousReps: String,
    val weightInput: String,
    val repsInput: String,
    val isCompleted: Boolean
)

/** Pure Kotlin on purpose: org.json is only a stub in JVM tests. */
internal object ActiveWorkoutDraftCodec {

    fun encode(draft: ActiveWorkoutDraft): String = buildString {
        writeJson(
            mapOf(
                "draftVersion" to ACTIVE_WORKOUT_DRAFT_VERSION,
                "templateId" to draft.templateId,
                "workoutTitle" to draft.workoutTitle,
                "startedAtMillis" to draft.startedAtMillis,
                "lastActivityAtMillis" to draft.lastActivityAtMillis,
                "hasTemplateStructureChanged" to draft.hasTemplateStructureChanged,
                "initialItems" to draft.initialItems.map {
                    mapOf("blockId" to it.blockId, "exerciseId" to it.exerciseId)
                },
                "blocks" to draft.blocks.map { block ->
                    mapOf(
                        "blockId" to block.blockId,
                        "exerciseId" to block.exerciseId,
                        "isCardio" to block.isCardio,
                        "targetReps" to block.targetReps,
                        "restSeconds" to block.restSeconds,
                        "note" to block.note,
                        "isReplaced" to block.isReplaced,
                        "sets" to block.sets.map { set ->
                            mapOf(
                                "setNumber" to set.setNumber,
                                "targetReps" to set.targetReps,
                                "previousWeight" to set.previousWeight,
                                "previousReps" to set.previousReps,
                                "weightInput" to set.weightInput,
                                "repsInput" to set.repsInput,
                                "isCompleted" to set.isCompleted
                            )
                        }
                    )
                }
            )
        )
    }

    /** Null when [text] is truncated, corrupt or written by an unknown version. Never throws. */
    fun decode(text: String): ActiveWorkoutDraft? = runCatching {
        val root = JsonReader(text).readDocument().asObject()
        require(root.long("draftVersion") == ACTIVE_WORKOUT_DRAFT_VERSION.toLong())
        val startedAt = root.long("startedAtMillis")
        require(startedAt > 0L)
        val blocks = root.list("blocks").map { item ->
            val block = item.asObject()
            DraftBlock(
                blockId = block.long("blockId"),
                exerciseId = block.long("exerciseId"),
                isCardio = block.boolean("isCardio"),
                targetReps = block.string("targetReps"),
                restSeconds = block.int("restSeconds"),
                note = block.string("note"),
                isReplaced = block.boolean("isReplaced"),
                sets = block.list("sets").map { row ->
                    val set = row.asObject()
                    DraftSet(
                        setNumber = set.int("setNumber"),
                        targetReps = set.string("targetReps"),
                        previousWeight = set.string("previousWeight"),
                        previousReps = set.string("previousReps"),
                        weightInput = set.string("weightInput"),
                        repsInput = set.string("repsInput"),
                        isCompleted = set.boolean("isCompleted")
                    )
                }
            )
        }
        // The ids are list keys on screen: a duplicate would crash it
        require(blocks.distinctBy { it.blockId }.size == blocks.size)
        ActiveWorkoutDraft(
            templateId = root["templateId"]?.let { it as Long },
            workoutTitle = root.string("workoutTitle"),
            startedAtMillis = startedAt,
            lastActivityAtMillis = root.long("lastActivityAtMillis").coerceAtLeast(startedAt),
            hasTemplateStructureChanged = root.boolean("hasTemplateStructureChanged"),
            initialItems = root.list("initialItems").map { item ->
                val entry = item.asObject()
                DraftTemplateItem(entry.long("blockId"), entry.long("exerciseId"))
            },
            blocks = blocks
        )
    }.getOrNull()

    @Suppress("UNCHECKED_CAST")
    private fun Any?.asObject() = this as Map<String, Any?>
    private fun Map<String, Any?>.long(key: String) = getValue(key) as Long
    private fun Map<String, Any?>.int(key: String) = Math.toIntExact(long(key))
    private fun Map<String, Any?>.string(key: String) = getValue(key) as String
    private fun Map<String, Any?>.boolean(key: String) = getValue(key) as Boolean
    private fun Map<String, Any?>.list(key: String) = getValue(key) as List<*>
}

private fun StringBuilder.writeJson(value: Any?) {
    when (value) {
        is String -> writeJsonString(value)
        is Map<*, *> -> {
            append('{')
            value.entries.forEachIndexed { index, (key, item) ->
                if (index > 0) append(',')
                writeJsonString(key as String)
                append(':')
                writeJson(item)
            }
            append('}')
        }
        is List<*> -> {
            append('[')
            value.forEachIndexed { index, item ->
                if (index > 0) append(',')
                writeJson(item)
            }
            append(']')
        }
        null, is Boolean, is Int, is Long -> append(value)
        else -> error("Unsupported JSON value: $value")
    }
}

private fun StringBuilder.writeJsonString(value: String) {
    append('"')
    value.forEach { char ->
        when {
            char == '"' || char == '\\' -> append('\\').append(char)
            // Lone surrogates (half an emoji) would not survive UTF-8 either
            char < ' ' || char.isSurrogate() -> append("\\u").append(char.code.toString(16).padStart(4, '0'))
            else -> append(char)
        }
    }
    append('"')
}

/** Strict reader for the subset written above (integers only). Throws on anything else. */
private class JsonReader(private val text: String) {
    private var pos = 0

    fun readDocument(): Any? {
        val value = readValue()
        skipSpaces()
        require(pos == text.length)
        return value
    }

    private fun readValue(): Any? {
        skipSpaces()
        return when (text[pos]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't' -> readLiteral("true", true)
            'f' -> readLiteral("false", false)
            'n' -> readLiteral("null", null)
            else -> readLong()
        }
    }

    private fun readObject(): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        readSequence('{', '}') {
            skipSpaces()
            val key = readString()
            skipSpaces()
            expect(':')
            result[key] = readValue()
        }
        return result
    }

    private fun readArray(): List<Any?> {
        val result = ArrayList<Any?>()
        readSequence('[', ']') { result.add(readValue()) }
        return result
    }

    private inline fun readSequence(open: Char, close: Char, readItem: () -> Unit) {
        expect(open)
        skipSpaces()
        if (text[pos] == close) {
            pos++
            return
        }
        while (true) {
            readItem()
            skipSpaces()
            if (text[pos] == close) {
                pos++
                return
            }
            expect(',')
        }
    }

    private fun readString(): String {
        expect('"')
        val result = StringBuilder()
        while (true) {
            when (val char = text[pos++]) {
                '"' -> return result.toString()
                '\\' -> when (val escaped = text[pos++]) {
                    '"', '\\', '/' -> result.append(escaped)
                    'b' -> result.append('\b')
                    'f' -> result.append('\u000C')
                    'n' -> result.append('\n')
                    'r' -> result.append('\r')
                    't' -> result.append('\t')
                    'u' -> {
                        result.append(text.substring(pos, pos + 4).toInt(16).toChar())
                        pos += 4
                    }
                    else -> error("Unknown escape: $escaped")
                }
                else -> result.append(char)
            }
        }
    }

    private fun readLong(): Long {
        val start = pos
        while (pos < text.length && (text[pos] == '-' || text[pos].isDigit())) pos++
        return text.substring(start, pos).toLong()
    }

    private fun readLiteral(literal: String, value: Boolean?): Boolean? {
        require(text.startsWith(literal, pos))
        pos += literal.length
        return value
    }

    private fun expect(char: Char) {
        require(text[pos] == char)
        pos++
    }

    private fun skipSpaces() {
        while (pos < text.length && text[pos].isWhitespace()) pos++
    }
}
