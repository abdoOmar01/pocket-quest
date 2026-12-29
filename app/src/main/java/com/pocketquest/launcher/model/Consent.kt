package com.pocketquest.launcher.model

/**
 * What the player reads and agrees to before Pocket Quest asks Android for access to something of
 * theirs. Google Play has rules for these: say what is accessed, what for and where it goes, before
 * asking, and take only AGREE for a yes. Keep them in step with site/privacy.html.
 */
enum class Consent(val title: String, val intro: String, val uses: List<String>, val outro: String) {
    NOTIFICATIONS(
        "NOTIFICATION ACCESS",
        "With this access Pocket Quest can read your notifications: who they are from and what they say.",
        listOf(
            "LETTERS counts and shows them, opens and dismisses them, and sends the replies you write.",
            "BARD shows the song that is playing.",
        ),
        "None of it is stored, and it stays on this phone. A reply goes only to the app it answers.",
    ),
    LOCK(
        "ACCESSIBILITY SERVICE",
        "Double tap to lock uses Android's Accessibility service, because that is how Android lets a launcher lock the screen.",
        listOf(
            "It locks the phone when you double tap the sky.",
            "It pulls down Android's notification shade on phones where that works no other way.",
        ),
        "It cannot read your screen, is told nothing about what you do, and collects no data.",
    ),
    KEYBOARD(
        "YOUR KEYBOARD",
        "Whatever keyboard you use sees everything you type with it, passwords too. Android warns about that for every keyboard you add.",
        listOf(
            "This one hands what you type to the app you type in.",
            "To delete, and to know when a capital or a full stop is due, it looks at the text beside the cursor.",
            "PASTE asks that app to paste. What you copied is not read here.",
        ),
        "It stores nothing you type, keeps no list of your words, and sends none of it anywhere.",
    ),
    WEATHER(
        "YOUR ROUGH LOCATION",
        "WEATHER uses your approximate location to show your real weather, while the home screen or the LIVE wallpaper can be seen.",
        listOf(
            "About every half hour it goes to the weather service Open-Meteo.com, rounded to about 10 km, without a name, account or device id.",
            "The last place and its weather are kept on this phone until you turn WEATHER off.",
        ),
        "It is used for nothing else.",
    ),
    STEPS(
        "PHYSICAL ACTIVITY",
        "XP reads your phone's step counter.",
        listOf("It shows today's steps next to your goal."),
        "The count stays on this phone.",
    ),
    CALENDAR(
        "YOUR CALENDAR",
        "NEXT QUEST reads your calendar.",
        listOf("It shows the title and time of your next event, and opens it when you tap it."),
        "Events are not stored, and stay on this phone.",
    ),
}
