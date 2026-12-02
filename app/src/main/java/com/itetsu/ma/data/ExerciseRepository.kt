package com.itetsu.ma.data

import android.content.Context
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
data class Exercise(
    val id: String,
    val category: String,
    val minSeconds: Int,
    val title: Map<String, String>,
    val instruction: Map<String, String>,
)

@Serializable
data class Evidence(val title: String, val publisher: String, val url: String, val strength: String, val note: String)

@Serializable
private data class ExerciseLibrary(
    val exercises: List<Exercise>,
    val categories: Map<String, Map<String, String>>,
    val evidence: Map<String, Evidence>,
)

class ExerciseRepository(context: Context) {
    private val library by lazy {
        context.assets.open("exercises.json").bufferedReader().use { MaJson.decodeFromString<ExerciseLibrary>(it.readText()) }
    }
    val evidence get() = library.evidence.values

    fun forDuration(seconds: Int): List<Exercise> =
        library.exercises.filter { it.minSeconds <= seconds }.ifEmpty { listOf(library.exercises.minBy { it.minSeconds }) }

    fun category(exercise: Exercise, locale: Locale): String =
        localized(library.categories.getValue(exercise.category), locale)

    fun localized(text: Map<String, String>, locale: Locale): String =
        text[locale.toLanguageTag()] ?: text[if (locale.language == "zh" && locale.script != "Hant") "zh-Hans" else locale.language]
        ?: text.getValue("en")
}
