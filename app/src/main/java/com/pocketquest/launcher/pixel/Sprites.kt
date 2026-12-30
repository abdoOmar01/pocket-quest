package com.pocketquest.launcher.pixel

/**
 * A small hand-drawn sprite: rows of characters, each mapped to a color by [colors].
 * '.' (or any unmapped character) is transparent.
 */
class Sprite(val width: Int, val height: Int, val rows: List<String>, colors: Map<Char, Long>) {
    /** ARGB per pixel, row by row; 0 means transparent. */
    val pixels: IntArray = IntArray(width * height).also { out ->
        rows.forEachIndexed { y, row ->
            if (y < height) row.take(width).forEachIndexed { x, ch -> colors[ch]?.let { out[y * width + x] = it.toInt() } }
        }
    }
}

private const val K = 0xFF080820

private fun sprite(width: Int, height: Int, colors: Map<Char, Long>, vararg rows: String) =
    Sprite(width, height, rows.toList(), colors + ('k' to K))

private fun sprite16(colors: Map<Char, Long>, vararg rows: String) = sprite(16, 16, colors, *rows)

/** Sprites for the cursor, spells and HUD. App icons come from the real apps instead. */
object Sprites {
    /** A white glove with a red cuff, pointing right. */
    val hand = Sprite(
        13, 11,
        listOf(
            "...kkkk", ".kkkwwwkkkkk", "krkwwwwwwwwwk", "krkwwwwwwwwgk", "krkwwwwkkkkk", "krkwwwkwwwk",
            "krkwwwwkkk", "krkwwwkwwwk", "kskgwwwkkk", ".kkkggggk", "....kkkk",
        ),
        mapOf('k' to K, 'w' to 0xFFF8F8F8, 'g' to 0xFFA8B0C8, 'r' to 0xFFE04040, 's' to 0xFF962030),
    )

    val arrowUp = Sprite(7, 4, listOf("...g", "..ggg", ".ggggg", "ggggggg"), mapOf('g' to 0xFFF8D030))
    val arrowDown = Sprite(7, 4, listOf("ggggggg", ".ggggg", "..ggg", "...g"), mapOf('g' to 0xFFF8D030))

    /** Clears a field. */
    val cross = Sprite(7, 7, listOf("gg...gg", "ggg.ggg", ".ggggg", "..ggg", ".ggggg", "ggg.ggg", "gg...gg"), mapOf('g' to 0xFFA8B0C8))

    private fun control(vararg rows: String) = Sprite(7, 8, rows.toList(), mapOf('g' to 0xFFF8D030))
    val play = control("gg", "gggg", "ggggg", "ggggggg", "ggggggg", "ggggg", "gggg", "gg")
    val pause = control("ggg.ggg", "ggg.ggg", "ggg.ggg", "ggg.ggg", "ggg.ggg", "ggg.ggg", "ggg.ggg", "ggg.ggg")
    val next = control("g....gg", "gg...gg", "ggg..gg", "gggg.gg", "gggg.gg", "ggg..gg", "gg...gg", "g....gg")
    val previous = control("gg....g", "gg...gg", "gg..ggg", "gg.gggg", "gg.gggg", "gg..ggg", "gg...gg", "gg....g")

    // ---- The keyboard's own keys ----

    private fun sign(width: Int, color: Long, vararg rows: String) = Sprite(width, rows.size, rows.toList(), mapOf('g' to color))
    private val shiftRows = arrayOf(".....g", "....g.g", "...g...g", "..g.....g", ".g.......g", "gggg...gggg", "...g...g", "...g...g", "...ggggg")
    private val shiftOnRows = arrayOf(".....g", "....ggg", "...ggggg", "..ggggggg", ".ggggggggg", "ggggggggggg", "...ggggg", "...ggggg", "...ggggg")
    val shift = sign(11, 0xFFF8F8F8, *shiftRows)
    val shiftOn = sign(11, 0xFFF8D030, *shiftOnRows)

    /** With a bar under it: capitals until it is tapped again. */
    val shiftLock = sign(11, 0xFFF8D030, *shiftOnRows, "", "...ggggg", "...ggggg")
    val delete = sign(
        14, 0xFFF8F8F8,
        "....gggggggggg", "...ggggggggggg", "..ggg.gggg.ggg", ".ggggg.gg.gggg", "ggggggg..ggggg", ".ggggg.gg.gggg", "..ggg.gggg.ggg",
        "...ggggggggggg", "....gggggggggg",
    )

    /** A new line. */
    val enter = sign(12, 0xFF080820, "..........gg", "..........gg", "...g......gg", "..gg......gg", ".ggggggggggg", "gggggggggggg", ".ggg", "..gg", "...g")
    val globe = sign(
        11, 0xFFF8F8F8,
        "...ggggg", ".gg.g.g.gg", ".g..g.g..g", "g..g...g..g", "ggggggggggg", "g..g...g..g", "ggggggggggg", "g..g...g..g", ".g..g.g..g",
        ".gg.g.g.gg", "...ggggg",
    )
    val smiley = sign(
        11, 0xFFF8F8F8,
        "...ggggg", ".gg.....gg", ".g.......g", "g..g...g..g", "g..g...g..g", "g.........g", "g.g.....g.g", "g..ggggg..g", ".g..ggg..g",
        ".gg.....gg", "...ggggg",
    )
    val space = sign(14, 0xFFD0D8F0, "g............g", "g............g", "gggggggggggggg")

    /** The potion of the app's logo (ic_launcher_foreground.xml), smaller. */
    val potion = sprite16(
        mapOf(
            'a' to 0xFF58A8F8, 'b' to 0xFFA8D8FF, 'c' to 0xFF2C64D8, 'g' to 0xFF3A56B8,
            'o' to 0xFFC87830, 'd' to 0xFF8A4A18, 'w' to 0xFFF8F8F8,
        ),
        "......kkkk", "......kodk", ".....kkkkkk", ".....kwbggk", ".....kkkkkk", "......kwgk", ".....kwbggk",
        "....kwbggggk", "...kwbggggggk", "..kbbbbbbbbbbk", "..kwbaaaaaaack", "..kwaaawaaacck", "..kbaaaaaaacck",
        "...kaabaaacck", "....kaaacccck", ".....kkkkkkk",
    )

    // ---- The spells of MAGIC, on the grid of the app icons ----

    val light = sprite(
        20, 20,
        mapOf(
            'l' to 0xFF586078, 'c' to 0xFFF8F8F8, 'b' to 0xFFA8B0C8, 'd' to 0xFF687090, 'R' to 0xFFF88070, 'r' to 0xFFE04040,
            's' to 0xFF962030, 'w' to 0xFFF8F0D0,
        ),
        "", "", "", "....kkkkkkkkkkkk", "...kllllllllllllk", "....kkkkkkkkkkkk", "...kcccbbbbbbdddk", "...kcccbbbbbbdddk",
        "....kccbbbbbbddk", ".....kddddddddk", "......kRrrrrsk", "......kRrwwrsk", "......kRrwwrsk", "......kRrrrrsk",
        "......kssssssk", "......kRrrrrsk", ".......kkkkkk", "", "", "",
    )

    /** The flashlight while it shines. */
    val lightOn = sprite(
        20, 20,
        mapOf(
            'l' to 0xFFFFF8D0, 'c' to 0xFFF8F8F8, 'b' to 0xFFA8B0C8, 'd' to 0xFF687090, 'R' to 0xFFF88070, 'r' to 0xFFE04040,
            's' to 0xFF962030, 'w' to 0xFFF8F0D0, 'y' to 0x70F8D030, 'Y' to 0xC0F8E070, 'W' to 0xFFFFF8D0,
        ),
        "yyyYYYWWWWWWWWYYYyyy", ".yyyYYYWWWWWWYYYyyy", ".yyyYYYWWWWWWYYYyyy", "..yyyYYWWWWWWYYyyy", "..yyyYYYWWWWYYYyyy",
        "...yyyYYWWWWYYyyy", "....kkkkkkkkkkkk", "...kllllllllllllk", "....kkkkkkkkkkkk", "...kcccbbbbbbdddk",
        "...kcccbbbbbbdddk", "....kccbbbbbbddk", ".....kddddddddk", "......kRrrrrsk", "......kRrwwrsk", "......kRrwwrsk",
        "......kRrrrrsk", "......kssssssk", "......kRrrrrsk", ".......kkkkkk",
    )

    val alarm = sprite(
        20, 20,
        mapOf(
            'R' to 0xFFF88070, 'r' to 0xFFE04040, 's' to 0xFF962030, 'w' to 0xFFF8F8F8, 'q' to 0xFFD0D8F0, 'g' to 0xFF7880A0,
            'c' to 0xFFF8D030, 'd' to 0xFFA8B0C8,
        ),
        "...kkk...kk...kkk", "..kRRrk.kcck.kRRrk", ".kRRRrrkkcckkRRRrrk", ".kRRRrrkkcckkRRRrrk", ".kRRrrrkRRRRkRRrrrk",
        ".krrrrRRRRRRRrrrrsk", "..kssRRRwggwRrrssk", "...kRRwwwkwwwwrrk", "..kRRRwwwkwwwwrrrk", "..kRRwwwwkwwwwwrrk",
        "..kRRwwwwkwwwwwrrk", "..kRRgwwwkkkkwgrrk", "..kRRwwwwwwwwwqrsk", "..kRRwwwwwwwwqqrsk", "..krrrwwwwwwqqrssk",
        "...krrwwwwwqqqssk", "...kkrrrwggqrsskk", "..kddkrrrrrssskddk", "..kddkkksssskkkddk", "...kk...kkkk...kk",
    )

    val camera = sprite(
        20, 20,
        mapOf(
            'c' to 0xFFD0D8F0, 'b' to 0xFF98A0B8, 'd' to 0xFF586078, 'e' to 0xFF485068, 'y' to 0xFFF8E070, 'r' to 0xFFE04040,
            'R' to 0xFFF88070, 'B' to 0xFFA8D8FF, 'a' to 0xFF58A8F8, 'n' to 0xFF2C64D8, 'w' to 0xFFF8F8F8,
        ),
        "", "", "......kkkkkkkk", ".....kcccccccckkkk", ".....kbbyyyybbkRRrk", ".kkkkkbbbbbbbbkrrrk", "kcccccccccccccccccck",
        "kcbbbbbbkkkkbbbbbbdk", "kcbkkbbkcccckbbbyydk", "kcbbbbkcwwBackbbbbdk", "kcbbbbcBwBBaacbbbbdk", "kcbbbkcBBBaanckbbbdk",
        "kdddddcaaaaancdddddk", "keeeeekcaaanckeeeeek", "keeeeeekcccckeeeeeek", "keeeeeeekkkkeeeeeeek", "kddddddddddddddddddk",
        ".kkkkkkkkkkkkkkkkkk", "", "",
    )

    val orb = sprite(
        20, 20,
        mapOf(
            'w' to 0xFFF8F8F8, 'b' to 0xFFD8A8F8, 'a' to 0xFFA868E8, 'v' to 0xFF7840C0, 'n' to 0xFF4A2088, 'G' to 0xFFFFF0A0,
            'g' to 0xFFF8D030, 'o' to 0xFFB08A18, 'r' to 0xFFE04040,
        ),
        "........kkkk", "......kkbbbakk", ".....kwwbbbbaak", "....kwwwwbbbaaak", "...kwwwwwbbbbaaak", "..kbwwwwwbbbwaaavk",
        "..kbwwwwwbbbaaaavk", "..kbbbwwbbbbaaaavk", "..kbbbbbbbbabbavvk", "..kbbbbbbbabaaavvk", "..kaabwbaaaaaavvvk",
        "..kaaaaabaabawvvnk", "...kaaaaabbavvvvk", "....kaaaaaavvvvk", ".....kvvvvvvvvk", ".....kGGGGGGGGk", "....kgggggggoook",
        "...kGGGggrrgooook", "...kggggggggooook", "....kkkkkkkkkkkk",
    )

    private val green = mapOf(
        'a' to 0xFF40C060, 'b' to 0xFFA0F0A8, 'c' to 0xFF1F7A3C, 'w' to 0xFFF8F0D0, 'g' to 0xFFF8D030, 'q' to 0xFF7880A0,
    )

    /** The telephone without its [handset], which lies on it but can jump off. */
    val phone = sprite(
        20, 20, green,
        "", "", "", "", "", "",
        "......kkkkkkkk", "......kbbbbbbk", "......kaaaaaak", "....kbbaakkaaack", "....kaakwqwwkack",
        "...kbaawwwwqwaack", "...kaakqwggwwkack", "...kaakwwggwqkack", "..kbaaawqwwwwaaack", "..kaaaakwwqwkaaack",
        "..kaaaaaakkaaaaack", "..kcccccccccccccck", "...kkkkkkkkkkkkkk", "",
    )
    val handset = sprite(
        20, 20, green,
        "", "...kkkkkkkkkkkkkk", "..kbbbbbbbbbbbbbbk", ".kbbbaaaaaaaaaabbak", "kaaaaaaaaaaaaaaaaack", "kaaaaakkkkkkkkaaaack",
        "kaaaaak......kaaaack", "kccccck......kccccck", ".kkkkkk......kkkkkk",
    )

    // ---- Small things ----

    val lute = sprite16(
        mapOf(
            'b' to 0xFFF8C070, 'a' to 0xFFE08030, 's' to 0xFFA04A18, 'd' to 0xFF6A3410, 'n' to 0xFFB06A30, 'w' to 0xFFF8F0D0,
            'y' to 0xFFF8D030,
        ),
        ".............yyk", ".............yyd", "............kndk", "...........kwdk", "........kkkwdk", "....kkkkbawdk",
        "..kkbbabbwdk", ".kbbbbbbbbask", ".kbbbbwkbaask", "kbbbbwkkaask", "kbbbwbaassk", "kaaddaaaask", "kaaadaaassk",
        ".kaaaaassk", "..kaasssk", "...kkkkk",
    )

    val calendar = sprite16(
        mapOf(
            'w' to 0xFFF8F8F8, 'q' to 0xFFB8C0D8, 'R' to 0xFFF88070, 'r' to 0xFFE04040, 's' to 0xFF962030, 'g' to 0xFF7880A0,
            'c' to 0xFFD0D8F0,
        ),
        "....k......k", "...kck....kck", ".kkkckkkkkkckkk", "kRRRcRRRRRRcRRRk", "krrrrrrrrrrrrrrk", "kssssssssssssssk",
        "kwwwwwwwwwwwwwqk", "kwwwwwwwwwwwwwqk", "kwwgwgwgwgwgwwqk", "kwwwwwwwwwwwwwqk", "kwwgwgwgwrrgwwqk", "kwwwwwwwwrrwwwqk",
        "kwwgwgwgwgwgwwqk", "kwwwwwwwwwwwwwqk", "kqqqqqqqqqqqqqqk", ".kkkkkkkkkkkkkk",
    )

    /** A sealed letter: stands in for a sender that has no icon in ITEMS. */
    val letter = sprite16(
        mapOf(
            'w' to 0xFFFFFCF0, 'p' to 0xFFF8F0D0, 'q' to 0xFFE0D0A0, 's' to 0xFFC8A060, 'r' to 0xFFE04040, 'R' to 0xFFF88070,
            'n' to 0xFF962030,
        ),
        "", "", ".kkkkkkkkkkkkkk", "kwwwwwwwwwwwwwwk", "ksppppppppppppsk", "kpsppppppppppssk", "kppsppppppppspsk",
        "kpppsppRrppsppsk", "kppppsRRrrspppsk", "kpppqprrrrpqppsk", "kppqpprrrnppqpsk", "kpqpppprnppppqsk", "kssssssssssssssk",
        ".kkkkkkkkkkkkkk", "", "",
    )

    /** A scroll: stands in for a skill (app shortcut) whose icon hasn't loaded. */
    val scroll = sprite16(
        mapOf(
            'w' to 0xFFFFF4D0, 'p' to 0xFFF0D8A0, 'q' to 0xFFD8B878, 's' to 0xFFC8A060, 'o' to 0xFF8A5A28, 't' to 0xFF8A7048,
            'r' to 0xFFE04040, 'R' to 0xFFF88070, 'n' to 0xFF962030,
        ),
        ".kkkkkkkkkkkkkk", "kowwwwwwwwwwwwok", "kossssssssssssok", ".kkqqqqqqqqqqkk", "..kpppppppppqk", "..kppttttttpqk",
        "..kpppppppppqk", "..kppttttpppqk", "..kpppppppppqk", "..kpptttttRrqk", "..kppppppprrqk", "..kpppppppnpqk",
        ".kkpppppppppqkk", "kowwwwwwwwwwwwok", "kossssssssssssok", ".kkkkkkkkkkkkkk",
    )

    /** Beside LETTERS. */
    val envelope = sprite(
        10, 10,
        mapOf('w' to 0xFFFFFCF0, 'p' to 0xFFF8F0D0, 's' to 0xFFC8A060, 'r' to 0xFFE04040),
        "", ".kkkkkkkk", "kswwwwwwsk", "kpswwwwspk", "kppsrrsppk", "kpppsspppk", "kppppppppk", "kssssssssk", ".kkkkkkkk", "",
    )

    /** Beside HP while the phone charges. */
    val bolt = sprite(
        7, 9,
        mapOf('g' to 0xFFF8D030, 'y' to 0xFFFFF0A0),
        "...yyg", "...yg", "..yg", "..yyyg", "...yg", "..yg", "..g", ".g", "",
    )

    /** For LETTERS without a letter. */
    val mailbox = sprite(
        26, 22,
        mapOf(
            'd' to 0xFF8A5A30, 'n' to 0xFFB07840, 'o' to 0xFF5A3818, 'b' to 0xFF5878C8, 'c' to 0xFF98B8F8, 'e' to 0xFF4860B0,
            's' to 0xFF304080, 'r' to 0xFFE04040, 'R' to 0xFFF88070, 'q' to 0xFFD0D8F0, 'v' to 0xFF40905A,
        ),
        "", ".................qRRR", ".....kkkkkkkkkkkkqrrr", "....kbeecccccccccqccck", "...keeeeeecccccccqcccck",
        "..kbekkkkebbbbbbbqbbbsk", "..keekkkkeebbbbbbqbbbsk", "..kekkkkkkebbbbbbbbbbsk", "..kekkkkkkebbbbbbbbbbsk",
        "..kekkkkkkebbbbbbbbbbsk", "..kekkkkkkebbbbbbbbbbsk", "..kekkkkkkebbbbbbbbbbsk", "..kekkkkkkesssssssssssk",
        "..kessssssssssssssssssk", "...kkkkkkkknddokkkkkkk", "..........knddok", "..........knddok", "..........knddok",
        "..........knddok", "......v..vknddok..v", ".....vvvvvvvvvvvvvvvv", "...vvvvvvvvvvvvvvvvvvvv",
    )

    /** For ITEMS without an item. */
    val bag = sprite(
        22, 22,
        mapOf(
            'c' to 0xFFD8A060, 'b' to 0xFFB07840, 's' to 0xFF8A5A30, 'n' to 0xFF6A4020, 'g' to 0xFFF8D030, 'y' to 0xFFFFF0A0,
        ),
        "", ".....k.kk.kk.kk", "....kbkbbkbbkbbkk", "....kccccbbbbbbbbk", "....kbbbbbbbbbbbbk", ".....kcccbbbbbssk",
        ".....kcccbbbbbssk", ".....kyyygggggggk", ".....kcccccbbbbggg", "....kcccccccbbbgbg", "...kccccccccbbbgbgk",
        "...kccccccccbbbgbsk", "...kccccccyybbbbbsk", "..kbbccccyyygbbbsssk", "..kbbbbbbyyygbbbsssk", "...kbbbbbggggbbsssk",
        "...kbbbbbbggbbbsssk", "...kbbbbbbbbbbsssnk", "....kbbbbbbbssssnk", "....kknnnnnnnnnnkk", ".....kkkkkkkkkkkk", "",
    )
}
