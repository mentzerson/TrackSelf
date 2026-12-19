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
