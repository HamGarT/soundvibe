package com.hamgar.soundvibe.core.di

import android.app.Application
import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import com.hamgar.soundvibe.data.remote.lyrics.LyricsProvider
import com.hamgar.soundvibe.feature.onlinemusic.OnlineArtistShelfSource
import com.hamgar.soundvibe.feature.onlinemusic.OnlineSource
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineScope
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify
import kotlin.test.Test

/**
 * Checks that every dependency Koin is asked for is registered somewhere in the graph.
 *
 * Catches the plain case — a constructor parameter with no definition at all, usually a use
 * case added to a view model but never registered. Compilation cannot catch that, because
 * Koin resolves at runtime, and the unit tests cannot either, because they construct classes
 * directly and never touch the graph.
 *
 * **What it does not catch, verified by trying it:** a definition registered as the concrete
 * type while the consumer asks for an interface — `single { SessionStore(get()) }` against a
 * constructor taking `SessionStorage`. That combination crashed the app on launch once, and
 * this test still passes on it, because [verify] accepts a definition whose type is
 * *assignable* to the one requested while Koin's resolver at runtime matches the *declared*
 * type exactly. The check is more permissive than the thing it models.
 *
 * So this narrows the gap rather than closing it. Binding mistakes of that shape are still
 * only caught by launching the app.
 */
class DiGraphTest {

    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun `every declared dependency can be resolved`() {
        val providedElsewhere = listOf(
            // Handed in by androidContext() at startup rather than declared in a module.
            Context::class,
            Application::class,
            // The SQLDelight query objects are taken off the database instance
            // (`get<SoundvibeDatabase>().playEventQueries`) rather than constructed, but
            // verify() reflects on constructors and so goes looking for the driver they would
            // have taken. The driver itself comes from DatabaseDriverFactory, which is
            // registered.
            SqlDriver::class,
            // Same story for the HTTP client: soundvibeHttpClient() builds it and the engine
            // comes off the platform's classpath, so no definition declares one.
            HttpClientEngine::class,
            // BroadcastClient is handed a scope constructed inline in the module rather than
            // resolved, so it is owned by the definition instead of the graph.
            CoroutineScope::class,
            // OnlineTracksViewModel's page identity — which collection or channel it shows —
            // is handed in as a parameter by navigation (`parametersOf(source)`), never
            // resolved from the graph; see FeatureModule.
            OnlineSource::class,
            // The same for the See-all page: the shelf it opens (channel plus params) arrives
            // as a navigation parameter, not a definition.
            OnlineArtistShelfSource::class,
            // RemoteLyricsFetcher takes its provider queue as `List<LyricsProvider>`, but the
            // queue is assembled inside its own definition
            // (`listOf(get<LrclibProvider>(), get<SimpmusicProvider>())` in AppModule), so the
            // graph holds the two concrete providers and no binding for the interface — nor
            // could it: Koin maps one type to one definition, and this slot needs two.
            // verify() unwraps a List<T> constructor parameter and checks only T against the
            // graph, so the interface's absence reads as a missing definition.
            LyricsProvider::class,
        )

        // Verified as one graph, not module by module: view models live in featureModule but
        // take use cases from appModule, and verifying each alone reports every one of those
        // as missing.
        module { includes(appModule, platformModule, featureModule) }
            .verify(extraTypes = providedElsewhere)
    }
}
