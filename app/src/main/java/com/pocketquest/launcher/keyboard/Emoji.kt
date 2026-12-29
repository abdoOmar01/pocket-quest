package com.pocketquest.launcher.keyboard

/**
 * The emoji of the keyboard, in groups. Only ones that Android 8.0 already draws (Unicode 10), so that no key is
 * empty. Those that are plain signs by themselves have U+FE0F after them, which asks for the picture.
 */
enum class EmojiGroup(val spoken: String, rows: String) {
    FACES(
        "Faces",
        """
        😀 😁 😂 🤣 😃 😄 😅 😆  😉 😊 😋 😎 😍 😘 😗 😙  😚 🙂 🤗 🤩 🤔 🤨 😐 😑
        😶 🙄 😏 😣 😥 😮 🤐 😯  😪 😫 😴 😌 😛 😜 😝 🤤  😒 😓 😔 😕 🙃 🤑 😲 🙁
        😖 😞 😟 😤 😢 😭 😦 😧  😨 😩 🤯 😬 😰 😱 😳 🤪  😵 😡 😠 🤬 😷 🤒 🤕 😇
        """,
    ),
    HANDS(
        "Hands and hearts",
        """
        👍 👎 👌 ✌️ 🤞 🤟 🤘 🤙  👈 👉 👆 👇 ☝️ ✋ 🤚 👋  ✊ 👊 🤛 🤜 👏 🙌 🙏 💪
        ❤️ 🧡 💛 💚 💙 💜 🖤 💔  💕 💞 💓 💗 💖 💘 💝 💯  💋 👀 👻 💀 👽 🤖 💩 😈
        """,
    ),
    ANIMALS(
        "Animals and plants",
        """
        🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼  🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔  🐧 🐦 🐤 🦆 🦅 🦉 🐺 🐴
        🦄 🐝 🐛 🦋 🐌 🐞 🐜 🐢  🐍 🐙 🐠 🐬 🐳 🦈 🐊 🐘  🐫 🐎 🐑 🌵 🌴 🌲 🌹 🌻
        """,
    ),
    FOOD(
        "Food and drink",
        """
        🍎 🍊 🍋 🍌 🍉 🍇 🍓 🍒  🍑 🍍 🥝 🍅 🥑 🍆 🥕 🌽  🍞 🧀 🥚 🍳 🥞 🍗 🍔 🍟
        🍕 🌭 🌮 🌯 🥗 🍝 🍜 🍣  🍚 🍦 🍩 🍪 🎂 🍰 🍫 🍬  🍯 🥛 ☕ 🍵 🥤 🍽️ 🥄 🔪
        """,
    ),
    PLAY(
        "Play and travel",
        """
        🎮 🕹️ 🎲 🎯 🎨 🎤 🎧 🎸  ⚽ 🏀 🏈 🎾 🏐 🏆 🥇 🏅  🎉 🎊 🎈 🎁 🎬 🎵 🎶 🥁
        🚗 🚕 🚌 🚑 🚲 🚂 ✈️ 🚀  🚢 ⛵ 🏠 🏰 🕌 🏖️ 🏔️ 🗺️  🌍 🌙 ⭐ ☀️ ☁️ 🌧️ ❄️ 🌈
        """,
    ),
    THINGS("Things", "📱 💻 ⌚ 📷 📺 💡 🔦 🔋  📚 📖 ✏️ 📝 📎 📅 📌 💌  🔑 🔒 🔨 ⚔️ 🛡️ 🏹 💎 👑"),
    SIGNS("Signs", "✅ ❌ ❓ ❗ ⚠️ 🚫 ⛔ ♻️  🔥 ✨ ⚡ 💥 💫 💦 💤 💬  🔔 🔕 ⏰ ⏳ ⬆️ ⬇️ ⬅️ ➡️"),
    ;

    val emoji: List<String> = rows.trim().split(Regex("\\s+"))
}

/** One page full of emoji. */
class EmojiSheet(val group: EmojiGroup, val rows: List<List<Key>>)

object Emoji {
    const val COLUMNS = 8
    const val ROWS = 3

    /** Hands that come in the colors of skin. */
    private val hands = "👍 👎 👌 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 👋 ✊ 👊 🤛 🤜 👏 🙌 🙏 💪".split(' ').toSet()
    private val tones = linkedMapOf(
        "\uD83C\uDFFB" to "Light skin", "\uD83C\uDFFC" to "Medium light skin", "\uD83C\uDFFD" to "Medium skin",
        "\uD83C\uDFFE" to "Medium dark skin", "\uD83C\uDFFF" to "Dark skin",
    )

    /** Made when they are first looked at: most fields never see them. */
    val sheets: List<EmojiSheet> by lazy {
        EmojiGroup.entries.flatMap { group ->
            group.emoji.map(::key).chunked(COLUMNS).chunked(ROWS).map { EmojiSheet(group, it) }
        }
    }

    /** The sheet that [group] starts with. */
    fun first(group: EmojiGroup): Int = sheets.indexOfFirst { it.group == group }

    private fun key(text: String) = Key(
        Press.Type(text),
        text,
        // The color takes the place of the sign that asks for a picture.
        holds = if (text in hands) tones.keys.map { Choice(text.removeSuffix("\uFE0F") + it) } else emptyList(),
        spoken = nameOf(text),
        emoji = true,
    )

    /** What TalkBack says for a skin color, or null for any other text. */
    fun toneOf(text: String): String? = tones.entries.firstOrNull { text.length > it.key.length && text.endsWith(it.key) }?.value

    /** Unicode's own name, such as "Grinning face". */
    private fun nameOf(text: String): String = when (text) {
        "❤️" -> "Red heart"
        "✈️" -> "Airplane"
        else -> Character.getName(text.codePointAt(0)).orEmpty().lowercase().replaceFirstChar { it.uppercase() }
    }
}
