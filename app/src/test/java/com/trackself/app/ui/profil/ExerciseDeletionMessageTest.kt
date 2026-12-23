package com.trackself.app.ui.profil

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseDeletionMessageTest {

    @Test
    fun listsTheTemplatesThatLoseTheExercise() {
        assertEquals(
            "Cet exercice sera retiré de : Upper, Push. Tes séances déjà enregistrées sont conservées.",
            exerciseDeletionMessage(listOf("Upper", "Push"))
        )
        assertEquals(
            "Aucun modèle de séance ne l'utilise. Tes séances déjà enregistrées sont conservées.",
            exerciseDeletionMessage(emptyList())
        )
    }
}
