package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*

enum class WeaponCategory(val labelRu: String) {
    KNIFE("Ножи"),
    PISTOL("Пистолеты"),
    SMG("ПП"),
    RIFLE("Штурмовые"),
    SNIPER("Снайперские")
}

enum class TeamSide(val labelRu: String, val shortRu: String) {
    CT("Спецназ", "CT"),
    T("Террористы", "T"),
    SPECTATOR("Наблюдатель", "SPEC"),
    BOTH("Обе стороны", "ALL")
}

enum class WeaponGeometryStyle {
    AK_RIFLE,
    M4_RIFLE,
    FAMAS_RIFLE,
    AWM_SNIPER,
    P90_SMG,
    UMP_SMG,
    DEAGLE_PISTOL,
    USP_PISTOL,
    GLOCK_PISTOL,
    KARAMBIT_KNIFE,
    BUTTERFLY_KNIFE,
    BAYONET_KNIFE,
    COMBAT_KNIFE,
    C4_BOMB
}

data class WeaponDef(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val side: TeamSide,
    val price: Int,
    val killReward: Int,
    val baseDamage: Float,
    val headshotMult: Float,
    val armorPenetration: Float,
    val fireRateMs: Long,
    val magSize: Int,
    val reserveAmmo: Int,
    val reloadMs: Long,
    val moveSpeedMult: Float,
    val baseSpreadDeg: Float,
    val moveSpreadDeg: Float,
    val recoilPitch: Float,
    val recoilYawJitter: Float,
    val isAutomatic: Boolean,
    val hasScope: Boolean,
    val geometryStyle: WeaponGeometryStyle
)

enum class SkinRarity(
    val labelRu: String,
    val color: Color,
    val weight: Int
) {
    COMMON("Common", RarityCommon, 450),
    UNCOMMON("Uncommon", RarityUncommon, 280),
    RARE("Rare", RarityRare, 150),
    EPIC("Epic", RarityEpic, 75),
    LEGENDARY("Legendary", RarityLegendary, 30),
    ARCANE("Arcane", RarityArcane, 12),
    NAMELESS("Nameless", RarityNameless, 3)
}

enum class SkinPattern {
    MATTE,
    CARBON,
    DRAGON,
    CYBER,
    GOLD,
    TIGER,
    NEON,
    GRADIENT,
    CAMO
}

data class WeaponSkin(
    val id: String,
    val weaponId: String,
    val name: String,
    val collection: String,
    val rarity: SkinRarity,
    val primaryColor: Int,   // 0xRRGGBB
    val secondaryColor: Int, // 0xRRGGBB
    val accentColor: Int,    // 0xRRGGBB
    val pattern: SkinPattern,
    val marketPriceGold: Float
)

data class CaseDef(
    val id: String,
    val name: String,
    val subtitleRu: String,
    val priceGold: Int,
    val priceSilver: Int,
    val accentHex: Long,
    val skinPoolIds: List<String>
)

data class OwnedSkin(
    val instanceId: String,
    val skinId: String,
    val statTrackKills: Int = 0,
    val obtainedAt: Long = System.currentTimeMillis()
)

object WeaponCatalog {
    val weapons: List<WeaponDef> = listOf(
        WeaponDef(
            id = "knife",
            name = "Knife",
            category = WeaponCategory.KNIFE,
            side = TeamSide.BOTH,
            price = 0,
            killReward = 1500,
            baseDamage = 55f,
            headshotMult = 1.8f,
            armorPenetration = 0.9f,
            fireRateMs = 500L,
            magSize = 1,
            reserveAmmo = 0,
            reloadMs = 0L,
            moveSpeedMult = 1.15f,
            baseSpreadDeg = 0f,
            moveSpreadDeg = 0f,
            recoilPitch = 0f,
            recoilYawJitter = 0f,
            isAutomatic = false,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.COMBAT_KNIFE
        ),
        WeaponDef(
            id = "usp",
            name = "USP",
            category = WeaponCategory.PISTOL,
            side = TeamSide.CT,
            price = 0,
            killReward = 300,
            baseDamage = 35f,
            headshotMult = 3.2f,
            armorPenetration = 0.55f,
            fireRateMs = 190L,
            magSize = 12,
            reserveAmmo = 36,
            reloadMs = 1600L,
            moveSpeedMult = 1.05f,
            baseSpreadDeg = 0.6f,
            moveSpreadDeg = 2.0f,
            recoilPitch = 1.1f,
            recoilYawJitter = 0.45f,
            isAutomatic = false,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.USP_PISTOL
        ),
        WeaponDef(
            id = "g22",
            name = "G22",
            category = WeaponCategory.PISTOL,
            side = TeamSide.T,
            price = 0,
            killReward = 300,
            baseDamage = 28f,
            headshotMult = 3.0f,
            armorPenetration = 0.48f,
            fireRateMs = 160L,
            magSize = 20,
            reserveAmmo = 60,
            reloadMs = 1550L,
            moveSpeedMult = 1.05f,
            baseSpreadDeg = 0.75f,
            moveSpreadDeg = 1.8f,
            recoilPitch = 0.9f,
            recoilYawJitter = 0.5f,
            isAutomatic = false,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.GLOCK_PISTOL
        ),
        WeaponDef(
            id = "deagle",
            name = "Desert Eagle",
            category = WeaponCategory.PISTOL,
            side = TeamSide.BOTH,
            price = 700,
            killReward = 300,
            baseDamage = 63f,
            headshotMult = 3.5f,
            armorPenetration = 0.92f,
            fireRateMs = 320L,
            magSize = 7,
            reserveAmmo = 35,
            reloadMs = 1800L,
            moveSpeedMult = 1.0f,
            baseSpreadDeg = 0.55f,
            moveSpreadDeg = 3.8f,
            recoilPitch = 3.4f,
            recoilYawJitter = 1.1f,
            isAutomatic = false,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.DEAGLE_PISTOL
        ),
        WeaponDef(
            id = "ump45",
            name = "UMP45",
            category = WeaponCategory.SMG,
            side = TeamSide.BOTH,
            price = 1200,
            killReward = 600,
            baseDamage = 31f,
            headshotMult = 2.6f,
            armorPenetration = 0.65f,
            fireRateMs = 100L,
            magSize = 25,
            reserveAmmo = 100,
            reloadMs = 2000L,
            moveSpeedMult = 1.02f,
            baseSpreadDeg = 1.1f,
            moveSpreadDeg = 2.2f,
            recoilPitch = 1.05f,
            recoilYawJitter = 0.7f,
            isAutomatic = true,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.UMP_SMG
        ),
        WeaponDef(
            id = "p90",
            name = "P90",
            category = WeaponCategory.SMG,
            side = TeamSide.BOTH,
            price = 2350,
            killReward = 300,
            baseDamage = 26f,
            headshotMult = 2.4f,
            armorPenetration = 0.69f,
            fireRateMs = 75L,
            magSize = 50,
            reserveAmmo = 100,
            reloadMs = 2300L,
            moveSpeedMult = 1.03f,
            baseSpreadDeg = 1.35f,
            moveSpreadDeg = 1.9f,
            recoilPitch = 0.85f,
            recoilYawJitter = 0.85f,
            isAutomatic = true,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.P90_SMG
        ),
        WeaponDef(
            id = "famas",
            name = "FAMAS",
            category = WeaponCategory.RIFLE,
            side = TeamSide.CT,
            price = 2050,
            killReward = 300,
            baseDamage = 31f,
            headshotMult = 3.1f,
            armorPenetration = 0.72f,
            fireRateMs = 95L,
            magSize = 25,
            reserveAmmo = 90,
            reloadMs = 2150L,
            moveSpeedMult = 0.94f,
            baseSpreadDeg = 0.7f,
            moveSpreadDeg = 3.4f,
            recoilPitch = 1.35f,
            recoilYawJitter = 0.8f,
            isAutomatic = true,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.FAMAS_RIFLE
        ),
        WeaponDef(
            id = "akr",
            name = "AKR",
            category = WeaponCategory.RIFLE,
            side = TeamSide.T,
            price = 2700,
            killReward = 300,
            baseDamage = 38f,
            headshotMult = 3.8f,
            armorPenetration = 0.82f,
            fireRateMs = 100L,
            magSize = 30,
            reserveAmmo = 90,
            reloadMs = 2250L,
            moveSpeedMult = 0.90f,
            baseSpreadDeg = 0.45f,
            moveSpreadDeg = 4.2f,
            recoilPitch = 1.85f,
            recoilYawJitter = 1.15f,
            isAutomatic = true,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.AK_RIFLE
        ),
        WeaponDef(
            id = "m4",
            name = "M4",
            category = WeaponCategory.RIFLE,
            side = TeamSide.CT,
            price = 2900,
            killReward = 300,
            baseDamage = 33f,
            headshotMult = 3.2f,
            armorPenetration = 0.76f,
            fireRateMs = 90L,
            magSize = 30,
            reserveAmmo = 90,
            reloadMs = 2100L,
            moveSpeedMult = 0.92f,
            baseSpreadDeg = 0.38f,
            moveSpreadDeg = 3.6f,
            recoilPitch = 1.25f,
            recoilYawJitter = 0.7f,
            isAutomatic = true,
            hasScope = false,
            geometryStyle = WeaponGeometryStyle.M4_RIFLE
        ),
        WeaponDef(
            id = "awm",
            name = "AWM",
            category = WeaponCategory.SNIPER,
            side = TeamSide.BOTH,
            price = 4750,
            killReward = 150,
            baseDamage = 115f,
            headshotMult = 4.0f,
            armorPenetration = 0.98f,
            fireRateMs = 1350L,
            magSize = 10,
            reserveAmmo = 30,
            reloadMs = 2600L,
            moveSpeedMult = 0.84f,
            baseSpreadDeg = 0.08f,
            moveSpreadDeg = 7.5f,
            recoilPitch = 4.5f,
            recoilYawJitter = 0.6f,
            isAutomatic = false,
            hasScope = true,
            geometryStyle = WeaponGeometryStyle.AWM_SNIPER
        )
    )

    val skins: List<WeaponSkin> = listOf(
        // Default / Starter skins
        WeaponSkin("akr_default", "akr", "Standard", "Base", SkinRarity.COMMON, 0x373B40, 0x6D4C41, 0x1E2229, SkinPattern.MATTE, 0.5f),
        WeaponSkin("m4_default", "m4", "Standard", "Base", SkinRarity.COMMON, 0x262B33, 0x1C2026, 0x455A64, SkinPattern.MATTE, 0.5f),
        WeaponSkin("awm_default", "awm", "Standard", "Base", SkinRarity.COMMON, 0x2E4735, 0x1B2620, 0x111518, SkinPattern.MATTE, 0.8f),
        WeaponSkin("deagle_default", "deagle", "Standard", "Base", SkinRarity.COMMON, 0x78828E, 0x21262D, 0x454D57, SkinPattern.MATTE, 0.5f),
        WeaponSkin("usp_default", "usp", "Standard", "Base", SkinRarity.COMMON, 0x2B303A, 0x16191F, 0x546E7A, SkinPattern.MATTE, 0.4f),
        WeaponSkin("g22_default", "g22", "Standard", "Base", SkinRarity.COMMON, 0x2E3440, 0x1C2026, 0x4C566A, SkinPattern.MATTE, 0.4f),
        WeaponSkin("p90_default", "p90", "Standard", "Base", SkinRarity.COMMON, 0x2F353D, 0x1A1E24, 0x5C6773, SkinPattern.MATTE, 0.4f),
        WeaponSkin("ump45_default", "ump45", "Standard", "Base", SkinRarity.COMMON, 0x2B3038, 0x191D24, 0x48505C, SkinPattern.MATTE, 0.4f),
        WeaponSkin("famas_default", "famas", "Standard", "Base", SkinRarity.COMMON, 0x333942, 0x1D2129, 0x5A6370, SkinPattern.MATTE, 0.4f),
        WeaponSkin("knife_default", "knife", "Combat", "Base", SkinRarity.COMMON, 0x8B95A1, 0x21252B, 0xCFD8DC, SkinPattern.MATTE, 1.0f),

        // Origin & Furious & Rival Collectible Skins
        WeaponSkin("akr_carbon", "akr", "Carbon", "Origin", SkinRarity.RARE, 0x1B1E24, 0x2B303A, 0xFF5252, SkinPattern.CARBON, 18.0f),
        WeaponSkin("akr_tiger", "akr", "Tiger", "Origin", SkinRarity.UNCOMMON, 0xFF8F00, 0x211810, 0xFFD54F, SkinPattern.TIGER, 6.5f),
        WeaponSkin("akr_necromancer", "akr", "Necromancer", "Furious", SkinRarity.EPIC, 0x2A0E3D, 0x10101A, 0xD500F9, SkinPattern.CYBER, 68.0f),
        WeaponSkin("akr_treasure", "akr", "Treasure Hunter", "Origin", SkinRarity.ARCANE, 0xFFD54F, 0x5D4037, 0xFFAB00, SkinPattern.GOLD, 1850.0f),
        WeaponSkin("akr_dragon", "akr", "Dragon", "Rival", SkinRarity.LEGENDARY, 0xB71C1C, 0x1A1A20, 0xFFB300, SkinPattern.DRAGON, 240.0f),

        WeaponSkin("m4_predator", "m4", "Predator", "Origin", SkinRarity.RARE, 0x2E3B2B, 0x1A1F1B, 0x8BC34A, SkinPattern.CAMO, 14.0f),
        WeaponSkin("m4_samurai", "m4", "Samurai", "Rival", SkinRarity.ARCANE, 0xC62828, 0x14171F, 0xF5F5F5, SkinPattern.DRAGON, 920.0f),
        WeaponSkin("m4_necromancer", "m4", "Necromancer", "Furious", SkinRarity.EPIC, 0x1E1035, 0x0B0E18, 0xAA00FF, SkinPattern.NEON, 95.0f),
        WeaponSkin("m4_lizard", "m4", "Lizard", "Furious", SkinRarity.LEGENDARY, 0x00695C, 0x102027, 0x00E676, SkinPattern.CYBER, 210.0f),

        WeaponSkin("awm_sport", "awm", "Sport V2", "Origin", SkinRarity.ARCANE, 0xD50000, 0x1A1A1A, 0xFFFFFF, SkinPattern.GRADIENT, 1450.0f),
        WeaponSkin("awm_genesis", "awm", "Genesis", "Origin", SkinRarity.LEGENDARY, 0x0D1B2A, 0x1B263B, 0x00E5FF, SkinPattern.CYBER, 380.0f),
        WeaponSkin("awm_treasure", "awm", "Treasure Hunter", "Rival", SkinRarity.ARCANE, 0xFFB300, 0x3E2723, 0xFFE082, SkinPattern.GOLD, 1600.0f),
        WeaponSkin("awm_phoenix", "awm", "Phoenix", "Furious", SkinRarity.EPIC, 0xE65100, 0x26120B, 0xFFCC80, SkinPattern.DRAGON, 110.0f),

        WeaponSkin("deagle_dragon_glass", "deagle", "Dragon Glass", "Rival", SkinRarity.ARCANE, 0x00838F, 0x102027, 0x18FFFF, SkinPattern.DRAGON, 640.0f),
        WeaponSkin("deagle_morgan", "deagle", "Morgan", "Furious", SkinRarity.EPIC, 0x880E4F, 0x1D111A, 0xFF4081, SkinPattern.GRADIENT, 52.0f),
        WeaponSkin("deagle_predator", "deagle", "Predator", "Origin", SkinRarity.RARE, 0x455A64, 0x1C242B, 0xFF6D00, SkinPattern.TIGER, 16.0f),

        WeaponSkin("usp_genesis", "usp", "Genesis", "Furious", SkinRarity.ARCANE, 0x121A2B, 0x0A0E17, 0x00E5FF, SkinPattern.CYBER, 780.0f),
        WeaponSkin("usp_pisces", "usp", "Pisces", "Rival", SkinRarity.RARE, 0x1565C0, 0x0D1B2A, 0x82B1FF, SkinPattern.GRADIENT, 22.0f),
        WeaponSkin("g22_nest", "g22", "Nest", "Origin", SkinRarity.EPIC, 0x263238, 0x10171C, 0x69F0AE, SkinPattern.NEON, 44.0f),
        WeaponSkin("g22_relic", "g22", "Relic", "Rival", SkinRarity.UNCOMMON, 0x5D4037, 0x261B16, 0xFFAB40, SkinPattern.CAMO, 5.0f),

        WeaponSkin("p90_jungle", "p90", "Jungle", "Origin", SkinRarity.UNCOMMON, 0x2E7D32, 0x1B3A1D, 0xA5D6A7, SkinPattern.CAMO, 4.5f),
        WeaponSkin("p90_pilot", "p90", "Pilot", "Furious", SkinRarity.RARE, 0x37474F, 0x141B20, 0xFFD740, SkinPattern.CARBON, 15.0f),
        WeaponSkin("ump45_cyberpunk", "ump45", "Cyberpunk", "Rival", SkinRarity.EPIC, 0x311B92, 0x110B29, 0x00E5FF, SkinPattern.NEON, 48.0f),
        WeaponSkin("famas_fury", "famas", "Fury", "Furious", SkinRarity.LEGENDARY, 0xB71C1C, 0x1A1010, 0xFF8A65, SkinPattern.DRAGON, 175.0f),

        // Knives (Rare / Arcane / Nameless)
        WeaponSkin("knife_karambit_gold", "knife", "Karambit Gold", "Origin", SkinRarity.NAMELESS, 0xFFD740, 0x8D6E00, 0xFFF8E1, SkinPattern.GOLD, 12000.0f),
        WeaponSkin("knife_karambit_dragon", "knife", "Karambit Dragon Glass", "Furious", SkinRarity.ARCANE, 0x0097A7, 0x0D1F2D, 0x00E5FF, SkinPattern.DRAGON, 3200.0f),
        WeaponSkin("knife_butterfly_legacy", "knife", "Butterfly Legacy", "Rival", SkinRarity.ARCANE, 0x6A1B9A, 0x160E24, 0xEA80FC, SkinPattern.GRADIENT, 2800.0f),
        WeaponSkin("knife_m9_universe", "knife", "M9 Bayonet Universe", "Origin", SkinRarity.ARCANE, 0x1A237E, 0x0A0E24, 0x7C4DFF, SkinPattern.NEON, 3900.0f)
    )

    val cases: List<CaseDef> = listOf(
        CaseDef(
            id = "case_origin",
            name = "ORIGIN CASE",
            subtitleRu = "Классическая коллекция • Шанс на Karambit Gold",
            priceGold = 100,
            priceSilver = 1200,
            accentHex = 0xFFFFB300,
            skinPoolIds = listOf(
                "akr_tiger", "p90_jungle", "akr_carbon", "m4_predator", "deagle_predator",
                "g22_nest", "awm_genesis", "akr_treasure", "awm_sport", "knife_m9_universe", "knife_karambit_gold"
            )
        ),
        CaseDef(
            id = "case_furious",
            name = "FURIOUS CASE",
            subtitleRu = "Яростные скины • M4 Necromancer и Dragon Glass",
            priceGold = 120,
            priceSilver = 1500,
            accentHex = 0xFFFF3D57,
            skinPoolIds = listOf(
                "g22_relic", "p90_pilot", "akr_necromancer", "m4_necromancer",
                "deagle_morgan", "awm_phoenix", "m4_lizard", "famas_fury",
                "usp_genesis", "knife_karambit_dragon"
            )
        ),
        CaseDef(
            id = "case_rival",
            name = "RIVAL CASE",
            subtitleRu = "Боевое соперничество • M4 Samurai & Butterfly",
            priceGold = 150,
            priceSilver = 1800,
            accentHex = 0xFF00E5FF,
            skinPoolIds = listOf(
                "g22_relic", "usp_pisces", "ump45_cyberpunk", "akr_dragon",
                "m4_samurai", "deagle_dragon_glass", "awm_treasure", "knife_butterfly_legacy"
            )
        ),
        CaseDef(
            id = "box_empire",
            name = "EMPIRE BOX",
            subtitleRu = "Доступный бокс за серебро для быстрого старта",
            priceGold = 50,
            priceSilver = 500,
            accentHex = 0xFFAB47BC,
            skinPoolIds = listOf(
                "akr_tiger", "p90_jungle", "g22_relic", "usp_pisces",
                "akr_carbon", "deagle_predator", "m4_predator", "ump45_cyberpunk"
            )
        )
    )

    fun weaponById(id: String): WeaponDef =
        weapons.firstOrNull { it.id == id } ?: weapons.first()

    fun skinById(id: String): WeaponSkin =
        skins.firstOrNull { it.id == id } ?: skins.first()

    fun defaultSkinForWeapon(weaponId: String): WeaponSkin =
        skins.firstOrNull { it.weaponId == weaponId && it.rarity == SkinRarity.COMMON } ?: skins.first()
}
