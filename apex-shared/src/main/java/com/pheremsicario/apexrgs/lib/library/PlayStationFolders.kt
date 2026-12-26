package com.pheremsicario.apexrgs.lib.library

// ISO headers and serials can look like PS1 discs even when the game needs a different emulator.
internal object PlayStationFolders {
    fun supportedSystem(
        folder: GameSystem?,
        extension: String,
    ): SystemID? = folder?.takeIf { extension.lowercase() in it.supportedExtensions }?.id

    fun isRetiredFolder(path: String?): Boolean =
        path?.substringBeforeLast('/', "")?.split('/')?.any {
            it.substringAfterLast(':').lowercase() in setOf("ps3", "playstation 3", "ps4", "playstation 4")
        } == true

    fun systemForFile(path: String?): GameSystem? {
        if (isRetiredFolder(path)) return null
        val parent = path?.substringBeforeLast('/', "") ?: return null
        for (part in parent.split('/').asReversed()) {
            val name = part.substringAfterLast(':').trim().lowercase()
            val id =
                when (name) {
                    "ps1", "psx", "playstation", "playstation 1" -> SystemID.PSX
                    "ps2", "playstation 2" -> SystemID.PS2
                    "psp", "playstation portable" -> SystemID.PSP
                    "gamecube", "game cube", "gc", "ngc", "nintendo gamecube", "nintendo - gamecube",
                    "nintendo gamecube (gc)", "gamecube (gc)", "nintendo game cube",
                    -> SystemID.GAMECUBE
                    "segacd", "sega cd", "mega cd", "mega-cd", "scd" -> SystemID.SEGACD
                    // Exact folder names only: "dc" as a substring
                    // would false-positive half the library, and
                    // sdc (Dreamcast) must never collapse into
                    // scd (Sega CD).
                    "dreamcast", "sega dreamcast", "sdc", "dc" -> SystemID.DREAMCAST
                    "sg-1000", "sg1000", "master system", "sms" -> SystemID.SMS
                    else -> continue
                }
            return GameSystem.findById(id.dbname)
        }
        return null
    }
}
