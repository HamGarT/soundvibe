package com.hamgar.soundvibe.domain.model

/**
 * Which shelf of the discovery grid a category belongs on.
 *
 * The search screen shows genres and moods separately, the way YouTube Music does, because
 * they answer different questions: a genre is a lineage, a mood is a moment. The split is a
 * property of the category rather than two lists, so adding one is a single entry either way.
 */
enum class DiscoverySection { GENRE, MOOD }

/**
 * One tile of the discovery grid — "Pop", "Chill", "Workout".
 *
 * Deliberately not a genre tag on [Song]: the local library carries no genre metadata, and
 * assigning one would be inventing a fact. A category instead names what the *user* is looking
 * for, and [query] is what YouTube Music is asked for when the tile is opened — the same
 * internet search the field performs, with a curated phrase behind it.
 *
 * The tile's colour is not stored here: the UI derives it from [id], so the catalog stays data
 * and nothing about a category's identity is coupled to a palette.
 */
data class DiscoveryCategory(
    val id: String,
    val title: String,
    /** One line under the title on the tile and in the category page's hero. */
    val tagline: String,
    /** The phrase sent to the internet search when this category is opened. */
    val query: String,
    val section: DiscoverySection,
)
