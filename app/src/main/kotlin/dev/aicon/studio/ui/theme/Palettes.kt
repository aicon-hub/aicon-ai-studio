package dev.aicon.studio.ui.theme

/**
 * Selectable colour themes. Each palette has six shades, dark to light.
 * Palettes only apply when the user picks one; the default stays the AiCoN iris.
 */
data class Palette(val id: String, val name: String, val shades: List<Long>)

object Palettes {
    val all: List<Palette> = listOf(
    Palette("midnight_emerald", "Midnight Emerald", listOf(0xFF071D16L, 0xFF0E3B2EL, 0xFF174D38L, 0xFF2E7D5BL, 0xFF5EBE97L, 0xFFD6F7E8L)),
    Palette("sunset_coral", "Sunset Coral", listOf(0xFF351016L, 0xFFA52E36L, 0xFFE25454L, 0xFFFF806AL, 0xFFFFB29DL, 0xFFFFE5DEL)),
    Palette("arctic_ice", "Arctic Ice", listOf(0xFF0B2A3DL, 0xFF104E6FL, 0xFF1E7EA0L, 0xFF4DB6D6L, 0xFFA9E4F7L, 0xFFE6F8FFL)),
    Palette("royal_sapphire", "Royal Sapphire", listOf(0xFF091747L, 0xFF0D2C8EL, 0xFF1746A2L, 0xFF3B82F6L, 0xFF7DB2FFL, 0xFFE6F0FFL)),
    Palette("champagne_gold", "Champagne Gold", listOf(0xFF2E1A05L, 0xFF5C3311L, 0xFFA66B2EL, 0xFFD1A450L, 0xFFF2D7A4L, 0xFFFFF5E1L)),
    Palette("dusty_rose", "Dusty Rose", listOf(0xFF381A27L, 0xFF6E2D40L, 0xFF98546DL, 0xFFC27C92L, 0xFFE7A9BAL, 0xFFF7E4E9L)),
    Palette("cyber_lime", "Cyber Lime", listOf(0xFF0B1405L, 0xFF1F3D0DL, 0xFF4A7C0EL, 0xFF8FD728L, 0xFFC7F45BL, 0xFFEAFED6L)),
    Palette("teal_ocean", "Teal Ocean", listOf(0xFF062C30L, 0xFF0B6B6EL, 0xFF0FA3A8L, 0xFF2ED4C7L, 0xFF82ECE4L, 0xFFD9FAF6L)),
    Palette("amethyst", "Amethyst", listOf(0xFF24103DL, 0xFF4B1E7AL, 0xFF7038A5L, 0xFFA56DE2L, 0xFFD6B6F5L, 0xFFF3E8FFL)),
    Palette("burnt_copper", "Burnt Copper", listOf(0xFF3B1F0EL, 0xFF6A2E14L, 0xFFA14E22L, 0xFFD2693CL, 0xFFE8A067L, 0xFFFCE9D8L)),
    )

    fun byId(id: String): Palette? = all.firstOrNull { it.id == id }
}
