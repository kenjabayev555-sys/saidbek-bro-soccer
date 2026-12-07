package com.example.game

import androidx.annotation.DrawableRes
import com.example.R

data class FootballerCard(
    val id: String,
    val name: String,
    val shortName: String,
    val rating: Int,
    val position: String,
    val roleGroup: String, // GK, DEF, MID, FWD
    val nation: String,
    val jerseyNumber: Int,
    @DrawableRes val portraitRes: Int,
    val pace: Int,
    val shooting: Int,
    val passing: Int,
    val dribbling: Int,
    val defending: Int,
    val physical: Int,
)

data class FormationSlot(
    val slotIndex: Int,
    val label: String,
    val xFraction: Float, // 0f (left) .. 1f (right)
    val yFraction: Float, // 0f (top/attack) .. 1f (bottom/GK)
)

data class FormationPreset(
    val id: String,
    val name: String,
    val slots: List<FormationSlot>,
)

object PlayerCardCatalog {

    val formations: List<FormationPreset> = listOf(
        FormationPreset(
            id = "4-1-2-3",
            name = "4-1-2-3",
            slots = listOf(
                // 3 Forwards
                FormationSlot(0, "LW", 0.20f, 0.14f),
                FormationSlot(1, "ST", 0.50f, 0.11f),
                FormationSlot(2, "RW", 0.80f, 0.14f),
                // 2 Central Midfielders
                FormationSlot(3, "CM", 0.31f, 0.35f),
                FormationSlot(4, "CM", 0.69f, 0.35f),
                // 1 Defensive Midfielder
                FormationSlot(5, "CDM", 0.50f, 0.52f),
                // 4 Defenders
                FormationSlot(6, "LB", 0.14f, 0.70f),
                FormationSlot(7, "CB", 0.38f, 0.72f),
                FormationSlot(8, "CB", 0.62f, 0.72f),
                FormationSlot(9, "RB", 0.86f, 0.70f),
                // 1 Goalkeeper
                FormationSlot(10, "GK", 0.50f, 0.90f),
            ),
        ),
        FormationPreset(
            id = "4-3-3",
            name = "4-3-3",
            slots = listOf(
                FormationSlot(0, "LW", 0.18f, 0.14f),
                FormationSlot(1, "ST", 0.50f, 0.12f),
                FormationSlot(2, "RW", 0.82f, 0.14f),
                FormationSlot(3, "CM", 0.24f, 0.43f),
                FormationSlot(4, "CM", 0.76f, 0.43f),
                FormationSlot(5, "CAM", 0.50f, 0.37f),
                FormationSlot(6, "LB", 0.14f, 0.69f),
                FormationSlot(7, "CB", 0.38f, 0.71f),
                FormationSlot(8, "CB", 0.62f, 0.71f),
                FormationSlot(9, "RB", 0.86f, 0.69f),
                FormationSlot(10, "GK", 0.50f, 0.90f),
            ),
        ),
        FormationPreset(
            id = "4-4-2",
            name = "4-4-2",
            slots = listOf(
                FormationSlot(0, "ST", 0.35f, 0.14f),
                FormationSlot(1, "ST", 0.65f, 0.14f),
                FormationSlot(2, "RM", 0.85f, 0.41f),
                FormationSlot(3, "CM", 0.38f, 0.43f),
                FormationSlot(4, "CM", 0.62f, 0.43f),
                FormationSlot(5, "LM", 0.15f, 0.41f),
                FormationSlot(6, "LB", 0.14f, 0.69f),
                FormationSlot(7, "CB", 0.38f, 0.71f),
                FormationSlot(8, "CB", 0.62f, 0.71f),
                FormationSlot(9, "RB", 0.86f, 0.69f),
                FormationSlot(10, "GK", 0.50f, 0.90f),
            ),
        ),
    )

    val cards: List<FootballerCard> = listOf(
        // --- Default 4-1-2-3 Starting XI (indices 0..10) ---
        FootballerCard(
            id = "vinicius",
            name = "Vinícius Júnior",
            shortName = "VINÍCIUS JR",
            rating = 90,
            position = "LW",
            roleGroup = "FWD",
            nation = "BRA",
            jerseyNumber = 7,
            portraitRes = R.drawable.img_card_vinicius_1796659668617,
            pace = 95,
            shooting = 84,
            passing = 82,
            dribbling = 94,
            defending = 32,
            physical = 69,
        ),
        FootballerCard(
            id = "haaland",
            name = "Erling Haaland",
            shortName = "E. HAALAND",
            rating = 92,
            position = "ST",
            roleGroup = "FWD",
            nation = "NOR",
            jerseyNumber = 9,
            portraitRes = R.drawable.img_card_haaland_1796659669053,
            pace = 89,
            shooting = 94,
            passing = 68,
            dribbling = 81,
            defending = 45,
            physical = 90,
        ),
        FootballerCard(
            id = "messi",
            name = "Lionel Messi",
            shortName = "L. MESSI",
            rating = 85,
            position = "RW",
            roleGroup = "FWD",
            nation = "ARG",
            jerseyNumber = 10,
            portraitRes = R.drawable.img_card_messi_1796659275683,
            pace = 80,
            shooting = 86,
            passing = 89,
            dribbling = 91,
            defending = 34,
            physical = 66,
        ),
        FootballerCard(
            id = "bellingham",
            name = "Jude Bellingham",
            shortName = "BELLINGHAM",
            rating = 90,
            position = "CM",
            roleGroup = "MID",
            nation = "ENG",
            jerseyNumber = 5,
            portraitRes = R.drawable.img_card_bellingham_1796659668298,
            pace = 82,
            shooting = 87,
            passing = 86,
            dribbling = 90,
            defending = 78,
            physical = 84,
        ),
        FootballerCard(
            id = "debruyne",
            name = "Kevin De Bruyne",
            shortName = "DE BRUYNE",
            rating = 90,
            position = "CM",
            roleGroup = "MID",
            nation = "BEL",
            jerseyNumber = 17,
            portraitRes = R.drawable.img_card_debruyne_1796659669133,
            pace = 72,
            shooting = 87,
            passing = 94,
            dribbling = 86,
            defending = 64,
            physical = 77,
        ),
        FootballerCard(
            id = "rodri",
            name = "Rodri",
            shortName = "RODRI",
            rating = 91,
            position = "CDM",
            roleGroup = "MID",
            nation = "ESP",
            jerseyNumber = 16,
            portraitRes = R.drawable.img_card_rodri_1796659668686,
            pace = 68,
            shooting = 82,
            passing = 89,
            dribbling = 84,
            defending = 88,
            physical = 86,
        ),
        FootballerCard(
            id = "davies",
            name = "Alphonso Davies",
            shortName = "A. DAVIES",
            rating = 84,
            position = "LB",
            roleGroup = "DEF",
            nation = "CAN",
            jerseyNumber = 19,
            portraitRes = R.drawable.img_card_davies_1796659685717,
            pace = 95,
            shooting = 69,
            passing = 78,
            dribbling = 85,
            defending = 78,
            physical = 79,
        ),
        FootballerCard(
            id = "vandijk",
            name = "Virgil van Dijk",
            shortName = "VAN DIJK",
            rating = 90,
            position = "CB",
            roleGroup = "DEF",
            nation = "NED",
            jerseyNumber = 4,
            portraitRes = R.drawable.img_card_vandijk_1796659684330,
            pace = 79,
            shooting = 60,
            passing = 74,
            dribbling = 72,
            defending = 91,
            physical = 88,
        ),
        FootballerCard(
            id = "saliba",
            name = "William Saliba",
            shortName = "W. SALIBA",
            rating = 87,
            position = "CB",
            roleGroup = "DEF",
            nation = "FRA",
            jerseyNumber = 2,
            portraitRes = R.drawable.img_card_saliba_1796659685663,
            pace = 82,
            shooting = 48,
            passing = 73,
            dribbling = 74,
            defending = 88,
            physical = 84,
        ),
        FootballerCard(
            id = "hakimi",
            name = "Achraf Hakimi",
            shortName = "A. HAKIMI",
            rating = 86,
            position = "RB",
            roleGroup = "DEF",
            nation = "MAR",
            jerseyNumber = 2,
            portraitRes = R.drawable.img_card_hakimi_1796659685682,
            pace = 92,
            shooting = 75,
            passing = 81,
            dribbling = 82,
            defending = 79,
            physical = 79,
        ),
        FootballerCard(
            id = "courtois",
            name = "Thibaut Courtois",
            shortName = "COURTOIS",
            rating = 89,
            position = "GK",
            roleGroup = "GK",
            nation = "BEL",
            jerseyNumber = 1,
            portraitRes = R.drawable.img_card_courtois_1796659686732,
            pace = 52,
            shooting = 45,
            passing = 76,
            dribbling = 62,
            defending = 88,
            physical = 89,
        ),

        // --- Default Substitutes / Zaxira (indices 11..16) ---
        FootballerCard(
            id = "ronaldo",
            name = "Cristiano Ronaldo",
            shortName = "C. RONALDO",
            rating = 85,
            position = "ST",
            roleGroup = "FWD",
            nation = "POR",
            jerseyNumber = 7,
            portraitRes = R.drawable.img_card_ronaldo_1796659274941,
            pace = 83,
            shooting = 89,
            passing = 79,
            dribbling = 84,
            defending = 36,
            physical = 78,
        ),
        FootballerCard(
            id = "mbappe",
            name = "Kylian Mbappé",
            shortName = "K. MBAPPÉ",
            rating = 85,
            position = "LW",
            roleGroup = "FWD",
            nation = "FRA",
            jerseyNumber = 9,
            portraitRes = R.drawable.img_card_mbappe_1796659277367,
            pace = 93,
            shooting = 85,
            passing = 80,
            dribbling = 88,
            defending = 38,
            physical = 76,
        ),
        FootballerCard(
            id = "yamal",
            name = "Lamine Yamal",
            shortName = "L. YAMAL",
            rating = 84,
            position = "RW",
            roleGroup = "FWD",
            nation = "ESP",
            jerseyNumber = 19,
            portraitRes = R.drawable.img_card_yamal_1796659703417,
            pace = 86,
            shooting = 78,
            passing = 82,
            dribbling = 89,
            defending = 32,
            physical = 60,
        ),
        FootballerCard(
            id = "pedri",
            name = "Pedri",
            shortName = "PEDRI",
            rating = 87,
            position = "CM",
            roleGroup = "MID",
            nation = "ESP",
            jerseyNumber = 8,
            portraitRes = R.drawable.img_card_pedri_1796659702259,
            pace = 79,
            shooting = 72,
            passing = 88,
            dribbling = 90,
            defending = 70,
            physical = 72,
        ),
        FootballerCard(
            id = "rudiger",
            name = "Antonio Rüdiger",
            shortName = "A. RÜDIGER",
            rating = 88,
            position = "CB",
            roleGroup = "DEF",
            nation = "GER",
            jerseyNumber = 22,
            portraitRes = R.drawable.img_card_rudiger_1796659702526,
            pace = 82,
            shooting = 56,
            passing = 71,
            dribbling = 69,
            defending = 88,
            physical = 89,
        ),
        FootballerCard(
            id = "donnarumma",
            name = "G. Donnarumma",
            shortName = "DONNARUMMA",
            rating = 89,
            position = "GK",
            roleGroup = "GK",
            nation = "ITA",
            jerseyNumber = 99,
            portraitRes = R.drawable.img_card_donnarumma_1796659703540,
            pace = 50,
            shooting = 44,
            passing = 74,
            dribbling = 60,
            defending = 87,
            physical = 88,
        ),
    )

    val defaultStartingIds: List<String> = cards.take(11).map { it.id }
    val defaultReserveIds: List<String> = cards.drop(11).map { it.id }

    fun findById(id: String): FootballerCard =
        cards.firstOrNull { it.id == id } ?: cards.first()

    fun findFormation(id: String): FormationPreset =
        formations.firstOrNull { it.id == id } ?: formations.first()

    fun normalizeSquad(startingIds: List<String>, reserveIds: List<String>): Pair<List<String>, List<String>> {
        val validIds = cards.map { it.id }.toSet()
        val seen = LinkedHashSet<String>()
        val cleanStart = startingIds.filter { it in validIds && seen.add(it) }.toMutableList()
        val cleanBench = reserveIds.filter { it in validIds && seen.add(it) }.toMutableList()

        for (c in cards) {
            if (seen.add(c.id)) {
                if (cleanStart.size < 11) cleanStart.add(c.id) else cleanBench.add(c.id)
            }
        }
        while (cleanStart.size < 11 && cleanBench.isNotEmpty()) {
            cleanStart.add(cleanBench.removeAt(0))
        }
        while (cleanStart.size > 11) {
            cleanBench.add(0, cleanStart.removeAt(cleanStart.lastIndex))
        }
        return cleanStart to cleanBench
    }
}
