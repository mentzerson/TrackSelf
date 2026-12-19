package com.trackself.app.data.db

import java.util.Locale

/**
 * Complete French exercise catalog inspired by the reference screenshots (~120 exercises).
 * You can freely add, rename, or remove exercises here or directly inside the app!
 */
object ExerciseSeedData {

    val muscleGroups: List<String> = listOf(
        "Pectoraux",
        "Dos",
        "Épaules",
        "Biceps",
        "Triceps",
        "Quadriceps",
        "Ischios / Fessiers",
        "Mollets",
        "Adducteurs",
        "Abducteurs",
        "Abdominaux",
        "Avant-bras"
    )

    val subMusclesByGroup: Map<String, List<String>> = mapOf(
        "Pectoraux" to listOf("Faisceau supérieur", "Faisceau moyen", "Faisceau inférieur"),
        "Dos" to listOf("Grand dorsal (Largeur)", "Milieu du dos (Épaisseur)", "Trapèzes", "Lombaires"),
        "Épaules" to listOf("Faisceau antérieur", "Faisceau latéral", "Arrière d'épaule"),
        "Biceps" to listOf("Longue portion", "Courte portion", "Brachial"),
        "Triceps" to listOf("Longue portion", "Vaste externe", "Vaste interne"),
        "Quadriceps" to listOf("Droit fémoral", "Vaste externe", "Vaste interne"),
        "Ischios / Fessiers" to listOf("Ischio-jambiers", "Grand fessier", "Moyen fessier"),
        "Mollets" to listOf("Gastrocnémien", "Soléaire"),
        "Adducteurs" to listOf("Adducteurs"),
        "Abducteurs" to listOf("Abducteurs"),
        "Abdominaux" to listOf("Grand droit", "Obliques", "Transverse"),
        "Avant-bras" to listOf("Fléchisseurs", "Extenseurs", "Brachio-radial")
    )

    data class CardioZoneOption(
        val id: String,
        val name: String,
        val bpmRange: String,
        val description: String
    )

    data class CardioConfig(
        val zoneId: String? = null,
        val durationMinutes: Int? = null
    )

    val cardioZones: List<CardioZoneOption> = listOf(
        CardioZoneOption(
            id = "Zone 1",
            name = "Récupération",
            bpmRange = "~100–120 bpm (50–60 % FCmax)",
            description = "Effort très léger, échauffement et récupération active"
        ),
        CardioZoneOption(
            id = "Zone 2",
            name = "Endurance fondamentale",
            bpmRange = "~120–140 bpm (60–70 % FCmax)",
            description = "Allure conversationnelle, base aérobie et brûlage des lipides"
        ),
        CardioZoneOption(
            id = "Zone 3",
            name = "Tempo / Aérobie",
            bpmRange = "~140–160 bpm (70–80 % FCmax)",
            description = "Effort modéré soutenu, améliore l'endurance cardiovasculaire"
        ),
        CardioZoneOption(
            id = "Zone 4",
            name = "Seuil anaérobie",
            bpmRange = "~160–175 bpm (80–90 % FCmax)",
            description = "Effort intense, fractionné long, repousse le seuil"
        ),
        CardioZoneOption(
            id = "Zone 5",
            name = "Effort maximal (HIIT)",
            bpmRange = "~175+ bpm (90–100 % FCmax)",
            description = "Sprints courts et VO2max, intensité maximale"
        )
    )

    fun cardioZoneById(zoneId: String?): CardioZoneOption? {
        if (zoneId.isNullOrBlank()) return null
        return cardioZones.firstOrNull { it.id.equals(zoneId.trim(), ignoreCase = true) }
    }

    fun parseCardioConfig(raw: String): CardioConfig {
        if (raw.isBlank()) return CardioConfig()
        val zoneMatch = Regex("""Zone\s*[1-5]""", RegexOption.IGNORE_CASE)
            .find(raw)
            ?.value
            ?.replace(Regex("""\s+"""), " ")
            ?.replaceFirstChar { it.titlecase(Locale.FRANCE) }
        val normalizedZone = cardioZoneById(zoneMatch)?.id
        val durationMatch = Regex("""(\d{1,3})\s*min""", RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
        return CardioConfig(zoneId = normalizedZone, durationMinutes = durationMatch)
    }

    fun formatCardioConfig(zoneId: String?, durationMinutes: Int?): String {
        val parts = buildList {
            cardioZoneById(zoneId)?.let { add(it.id) }
            durationMinutes?.takeIf { it > 0 }?.let { add("$it min") }
        }
        return parts.joinToString(" · ")
    }

    const val SUB_MUSCLE_SEPARATOR = ", "

    fun subMusclesForGroup(muscleGroup: String): List<String> =
        subMusclesByGroup[muscleGroup].orEmpty()

    fun parseSubMuscles(raw: String): List<String> =
        raw.split(',', ';', '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun formatSubMuscles(subMuscles: Collection<String>): String =
        subMuscles.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SUB_MUSCLE_SEPARATOR)

    fun formatSubMusclesDisplay(subMuscles: Collection<String>): String =
        subMuscles.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" · ")

    fun effectiveSubMusclesFor(
        exerciseName: String,
        muscleGroup: String,
        storedSubMuscle: String
    ): List<String> {
        if (muscleGroup == "Cardio") return emptyList()
        return parseSubMuscles(storedSubMuscle).ifEmpty {
            listOfNotNull(defaultSubMuscleFor(exerciseName, muscleGroup).takeIf { it.isNotBlank() })
        }
    }

    fun defaultSubMuscleFor(exerciseName: String, muscleGroup: String): String {
        val lower = exerciseName.lowercase(Locale.FRANCE)
        return when (muscleGroup) {
            "Pectoraux" -> when {
                lower.contains("incliné") || lower.contains("poulie vis-à-vis basse") -> "Faisceau supérieur"
                lower.contains("décliné") || lower.contains("dips") || lower.contains("poulie vis-à-vis haute") ->
                    "Faisceau inférieur"
                else -> "Faisceau moyen"
            }
            "Dos" -> when {
                lower.contains("shrug") || lower.contains("kelso") || lower.contains("trapèze") -> "Trapèzes"
                lower.contains("lombaire") || lower.contains("hyperextension") -> "Lombaires"
                lower.contains("vertical") || lower.contains("traction") || lower.contains("pull-over") ||
                    lower.contains("poitrine") ->
                    "Grand dorsal (Largeur)"
                else -> "Milieu du dos (Épaisseur)"
            }
            "Épaules" -> when {
                lower.contains("arrière") || lower.contains("reverse") || lower.contains("oiseau") ||
                    lower.contains("face pull") -> "Arrière d'épaule"
                lower.contains("latéral") -> "Faisceau latéral"
                else -> "Faisceau antérieur"
            }
            "Biceps" -> when {
                lower.contains("marteau") || lower.contains("brachial") -> "Brachial"
                lower.contains("pupitre") || lower.contains("concentré") || lower.contains("courte") ->
                    "Courte portion"
                else -> "Longue portion"
            }
            "Triceps" -> when {
                lower.contains("au-dessus") || lower.contains("tête") || lower.contains("longue") ||
                    lower.contains("barre ez") -> "Longue portion"
                lower.contains("unilatérale") || lower.contains("barre droite") || lower.contains("interne") ||
                    lower.contains("supination") -> "Vaste interne"
                else -> "Vaste externe"
            }
            "Quadriceps" -> when {
                lower.contains("leg extension") -> "Droit fémoral"
                lower.contains("hack") || lower.contains("pendulum") || lower.contains("gobelet") ||
                    lower.contains("interne") -> "Vaste interne"
                else -> "Vaste externe"
            }
            "Ischios / Fessiers" -> when {
                lower.contains("leg curl") || lower.contains("rdl") || lower.contains("jambes tendues") ||
                    lower.contains("ischio") -> "Ischio-jambiers"
                lower.contains("kick back") || lower.contains("moyen fessier") -> "Moyen fessier"
                lower.contains("hip thrust") || lower.contains("fentes") || lower.contains("fessier") ->
                    "Grand fessier"
                else -> "Ischio-jambiers"
            }
            "Mollets" -> when {
                lower.contains("assise") || lower.contains("assis") || lower.contains("soléaire") -> "Soléaire"
                else -> "Gastrocnémien"
            }
            "Adducteurs" -> "Adducteurs"
            "Abducteurs" -> "Abducteurs"
            "Abdominaux" -> when {
                lower.contains("oblique") -> "Obliques"
                lower.contains("gainage") || lower.contains("planche") || lower.contains("transverse") ||
                    lower.contains("vacuum") -> "Transverse"
                else -> "Grand droit"
            }
            "Avant-bras" -> when {
                lower.contains("inversé") || lower.contains("brachio") -> "Brachio-radial"
                lower.contains("extension") || lower.contains("extenseur") -> "Extenseurs"
                else -> "Fléchisseurs"
            }
            "Cardio" -> ""
            else -> subMusclesForGroup(muscleGroup).firstOrNull() ?: ""
        }
    }

    fun defaultExercises(): List<ExerciseEntity> = buildList {
        fun addGroup(group: String, names: List<String>, isCardio: Boolean = false) {
            names.forEach { name ->
                add(
                    ExerciseEntity(
                        name = name,
                        muscleGroup = group,
                        subMuscle = defaultSubMuscleFor(name, group),
                        isBase = true,
                        isCardio = isCardio
                    )
                )
            }
        }

        addGroup(
            "Pectoraux",
            listOf(
                "Chest Press",
                "Chest Press Incliné",
                "Développé assis machine",
                "Développé couché barre",
                "Développé couché haltères",
                "Développé couché Smith machine",
                "Développé décliné barre",
                "Développé décliné haltères",
                "Développé décliné Smith machine",
                "Développé incliné barre",
                "Développé incliné haltères",
                "Développé incliné Smith machine",
                "Dips lesté",
                "Écarté (Machine)",
                "Écarté assis machine (Pec Deck)",
                "Écarté assis machine unilatéral",
                "Écarté couché haltères",
                "Écarté incliné haltères",
                "Écarté poulie vis-à-vis haute",
                "Écarté poulie vis-à-vis basse",
                "Écarté poulie vis-à-vis milieu",
                "Pompes lestées",
                "Pompes poids de corps",
                "Pull-over haltère"
            )
        )

        addGroup(
            "Dos",
            listOf(
                "Bûcheron unilatéral haltère",
                "Kelso Shrugs Machine",
                "Pull-over barre",
                "Pull-over corde",
                "Pull-over unilatéral",
                "Tirage buste penché barre",
                "Tirage buste penché haltères",
                "Tirage horizontal prise neutre serrée",
                "Tirage horizontal prise neutre large",
                "Tirage horizontal pronation serrée",
                "Tirage horizontal pronation large",
                "Tirage horizontal supination serrée",
                "Tirage horizontal supination large",
                "Tirage horizontal unilatéral poulie",
                "Tirage horizontal unilatéral haltère",
                "Tirage Poitrine (Poulie)",
                "Tirage Poitrine Un Bras",
                "Tirage Unilatéral Machine",
                "Tirage vertical prise neutre serrée",
                "Tirage vertical prise neutre large",
                "Tirage vertical pronation large",
                "Tirage vertical pronation serrée",
                "Tirage vertical supination serrée",
                "Tirage vertical supination large",
                "Tirage vertical unilatéral poulie",
                "Traction lestée",
                "Traction poids de corps"
            )
        )

        addGroup(
            "Épaules",
            listOf(
                "Arrière d'épaule sur banc incliné",
                "Arrière d'épaule sur machine (Reverse Pec Deck)",
                "Arrière d'épaule unilatéral poulie",
                "Développé Épaules Assis (Machine)",
                "Développé militaire barre",
                "Développé militaire haltères",
                "Développé militaire Smith machine",
                "Élévation frontale barre",
                "Élévation frontale corde poulie",
                "Élévation frontale haltères",
                "Élévation latérale haltères",
                "Élévation latérale unilatérale haltère",
                "Élévation latérale unilatérale poulie",
                "Élévations Latérales Machine",
                "Shoulder Press",
                "Shoulder Press Circulaire"
            )
        )

        addGroup(
            "Biceps",
            listOf(
                "Curl biceps barre",
                "Curl biceps barre poulie",
                "Curl haltères",
                "Curl longue portion banc incliné",
                "Curl longue portion poulie basse",
                "Curl marteau corde",
                "Curl marteau haltères",
                "Curl pupitre barre libre",
                "Curl pupitre machine",
                "Curl unilatéral poulie"
            )
        )

        addGroup(
            "Triceps",
            listOf(
                "Développé couché prise serrée",
                "Dips focus triceps",
                "Extension triceps barre droite poulie",
                "Extension triceps barre EZ",
                "Extension triceps corde poulie haute",
                "Extension triceps corde au-dessus de la tête",
                "Extension triceps unilatérale poulie"
            )
        )

        addGroup(
            "Quadriceps",
            listOf(
                "Belt squat",
                "Gobelet squat",
                "Hack squat",
                "Leg extension",
                "Leg extension unilatéral",
                "Pendulum squat",
                "Presse horizontale",
                "Presse horizontale unilatérale",
                "Presse verticale",
                "Presse verticale unilatérale",
                "Squat barre libre",
                "Squat Smith machine"
            )
        )

        addGroup(
            "Ischios / Fessiers",
            listOf(
                "Fentes bulgares haltères",
                "Fentes bulgares Smith machine",
                "Fentes sur place haltères",
                "Fentes sur place Smith machine",
                "Hip thrust barre",
                "Hip thrust machine",
                "Kick back poulie",
                "Leg curl allongé",
                "Leg curl allongé unilatéral",
                "Leg curl assis",
                "Leg curl assis unilatéral",
                "Leg curl debout unilatéral",
                "Leg Curl (post SLDL)",
                "RDL Smith",
                "Soulevé de terre jambes tendues barre",
                "Soulevé de terre jambes tendues haltères"
            )
        )

        addGroup(
            "Mollets",
            listOf(
                "Extension mollet chaise assise",
                "Extension mollet presse horizontale",
                "Extension mollet presse verticale",
                "Extension mollet Smith machine debout",
                "Extension mollet Smith machine unilatéral"
            )
        )

        addGroup(
            "Adducteurs",
            listOf(
                "Adducteur assis machine",
                "Sumo sur presse verticale"
            )
        )

        addGroup(
            "Abducteurs",
            listOf(
                "Abducteur assis machine",
                "Abducteur poulie unilatéral"
            )
        )

        addGroup(
            "Abdominaux",
            listOf(
                "Crunch Machine",
                "Crunch obliques",
                "Crunch poulie",
                "Relevé de jambes"
            )
        )

        addGroup(
            "Avant-bras",
            listOf(
                "Curl inversé barre",
                "Flexion poignet haltères"
            )
        )

        addGroup(
            "Cardio",
            listOf(
                "Tapis incliné (Marche rapide)",
                "Vélo elliptique",
                "Escalier (StairMaster)"
            ),
            isCardio = true
        )
    }
}
