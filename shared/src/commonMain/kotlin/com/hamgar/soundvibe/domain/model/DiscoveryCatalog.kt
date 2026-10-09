package com.hamgar.soundvibe.domain.model

/**
 * The curated set of discovery tiles the search screen shows before a query is typed.
 *
 * Data rather than UI: the grid reads this list, so adding a category is one entry and no
 * widget changes. Each [DiscoveryCategory.query] is a plain phrase handed to the same
 * [com.hamgar.soundvibe.domain.repository.OnlineMusicRepository.search] the search field uses,
 * which is what keeps a tile honest — it opens a real search, not a hardcoded set of results.
 *
 * The catalog is intentionally small and generic: it names broad, durable categories rather
 * than chasing playlists that go stale, because it is a front door, not a recommendation
 * engine.
 */
object DiscoveryCatalog {

    val genres: List<DiscoveryCategory> = listOf(
        genre("pop", "Pop", "The biggest hooks right now"),
        genre("hiphop", "Hip-Hop", "Beats, bars and flow"),
        genre("rock", "Rock", "Guitars turned up"),
        genre("rnb", "R&B", "Smooth and soulful"),
        genre("electronic", "Electronic", "Synths and late nights"),
        genre("indie", "Indie", "Off the beaten path"),
        genre("jazz", "Jazz", "Standards and improvisation"),
        genre("classical", "Classical", "Orchestras and concertos"),
        genre("latin", "Latin", "Ritmo y sabor"),
        genre("kpop", "K-Pop", "Idols and anthems"),
        genre("country", "Country", "Tales from the heartland"),
        genre("metal", "Metal", "Heavy, fast and loud"),
        genre("reggae", "Reggae", "Island rhythms"),
        genre("blues", "Blues", "Twelve bars and a story"),
        genre("folk", "Folk", "Songs handed down"),
        genre("soul", "Soul", "Deep feeling, deep groove"),
    )

    val moods: List<DiscoveryCategory> = listOf(
        mood("chill", "Chill", "Wind down and unwind"),
        mood("feel-good", "Feel-good", "An instant lift"),
        mood("focus", "Focus", "Music to work to"),
        mood("workout", "Workout", "Push the pace"),
        mood("party", "Party", "Start the night"),
        mood("sleep", "Sleep", "Dusk to dawn"),
        mood("throwback", "Throwback", "Hits from back then"),
        mood("love", "Love", "Songs for two"),
        mood("sad", "Sad", "Sit with it"),
        mood("road-trip", "Road trip", "Windows down"),
    )

    /** Every category, either section. Used to resolve an id back to its tile. */
    val all: List<DiscoveryCategory> = genres + moods

    fun byId(id: String): DiscoveryCategory? = all.firstOrNull { it.id == id }

    private fun genre(id: String, title: String, tagline: String) = DiscoveryCategory(
        id = id,
        title = title,
        tagline = tagline,
        query = "$title music",
        section = DiscoverySection.GENRE,
    )

    private fun mood(id: String, title: String, tagline: String) = DiscoveryCategory(
        id = id,
        title = title,
        tagline = tagline,
        query = "$title songs",
        section = DiscoverySection.MOOD,
    )
}
