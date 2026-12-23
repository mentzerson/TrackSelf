package com.trackself.app.data.update

data class ChangelogEntry(
    val version: String,
    val date: String,
    val title: String,
    val highlights: List<String>
)

object AppChangelog {
    val entries: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            version = "1.1.0",
            date = "23 décembre 2026",
            title = "Palettes Signature, séances libres & progression",
            highlights = listOf(
                "6 palettes Signature en clair et en sombre : Or Obsidienne, Cobalt Minuit, Carbone Émeraude, Forge Carmin, Titane Mono et Améthyste, avec fondu fluide de l'une à l'autre.",
                "Halos discrets en haut des écrans et reflets sur tes badges de progression.",
                "Séances libres : entraîne-toi sans modèle, puis enregistre la séance comme modèle si elle te plaît.",
                "Ajout d'exercices et de cardio en pleine séance, avec création d'un nouvel exercice directement pendant un ajout ou un remplacement.",
                "Surcharge progressive plus complète : charge, 1RM estimé, reps, volume et séries, comparés série par série au même modèle de séance, même après une séance partielle.",
                "Tendances de poids interactives : touche 7, 30, 90 jours ou Au total pour cadrer le graphique, et touche ailleurs pour fermer la bulle.",
                "Bouton Partager repositionné sur la carte Évolution.",
                "Son de fin de repos : ta musique retrouve bien son volume après le bip, y compris sur Samsung.",
                "Fenêtre de mise à jour plus compacte, avec des notes de version mieux présentées.",
                "Objectifs de reps en fourchette (ex. 8-12) correctement pris en compte."
            )
        ),
        ChangelogEntry(
            version = "1.0.1",
            date = "20 décembre 2026",
            title = "Correctifs UX & confort en séance",
            highlights = listOf(
                "Remplacement d'un exercice en cours de séance sans modifier le modèle sauvegardé.",
                "Léger son discret en fin de temps de repos (option activable dans Profil, sans couper ta musique).",
                "Suppression rapide d'un exercice à 0/0 séries via une croix directement sur sa carte.",
                "Réorganisation fluide par appui long lors de la création et de l'édition d'une séance.",
                "Animation de transition directionnelle entre les templates dans l'historique."
            )
        ),
        ChangelogEntry(
            version = "1.0.0",
            date = "19 décembre 2026",
            title = "Lancement de TrackSelf 1.0",
            highlights = listOf(
                "Gestion complète des séances, templates personnalisés, séries et chronos de repos avec notification.",
                "Suivi Santé (pas et sommeil) via Android Health Connect et import d'historique Samsung Health.",
                "Bilans corporels complets avec mensurations, photos de progression locales et comparateur côte à côte.",
                "Graphiques de progression (charge max, 1RM estimé, volume), records personnels et historique détaillé.",
                "Thèmes clair/sombre et palettes de couleurs personnalisables dans toute l'application.",
                "Sauvegarde et restauration locale au format JSON.",
                "Vérification et installation intégrée des mises à jour via GitHub Releases."
            )
        )
    )
}
