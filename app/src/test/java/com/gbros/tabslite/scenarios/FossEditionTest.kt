package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.LoadingState
import com.gbros.tabslite.data.LocalAccountAuth
import com.gbros.tabslite.data.chord.ChordTuning
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.sync.SharingRules
import com.gbros.tabslite.data.tab.SongGenre
import com.gbros.tabslite.data.tab.TabDifficulty
import com.gbros.tabslite.data.tab.TabTuning
import com.gbros.tabslite.data.tuner.TunerInstrument
import com.gbros.tabslite.data.tuner.TuningPresets
import com.gbros.tabslite.testing.TestApp
import com.gbros.tabslite.ui.playlist.SharedPlaylistUiState
import com.gbros.tabslite.ui.tab.canShareTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Local features need no account; features that require a server account stay hidden. */
@RunWith(RobolectricTestRunner::class)
class FossEditionTest {
    @get:Rule
    val app = TestApp(Edition.FOSS)

    @Test
    fun theHomeMenuCreatesAndImportsTabsWithoutAnAccount() = app.scenario {
        val home = newHome().state.shown()

        assertFalse(home.showAccount)
        assertTrue(home.showImportTab)
        assertNull(home.createTabOnWebUrl)
        assertTrue(home.sendsFeedbackByEmail)
        assertFalse(home.showLeaveReview)
    }

    @Test
    fun theTabScreenOffersNotesRatingAndLocalVersionsWithoutAnAccount() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")

        val state = newTabScreen(tab.tabId).state.shown()

        assertTrue(state.loadingState is LoadingState.Success)
        assertTrue(state.showRating)
        assertTrue(state.showNote)
        assertTrue(state.showImport)
        assertFalse(state.sharesPrivateTab)
        assertFalse(state.canEditOwn)
        assertTrue(state.reportsProblemsByEmail)
        assertNull(state.newVersionOnWebUrl)
        assertEquals("https://tabslite.com/create/tab?song=${tab.songId}&fix=${tab.tabId}", state.suggestFixOnWebUrl)
    }

    @Test
    fun proInstrumentsAndTuningsAreAvailableInTheChordSheet() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")

        val screen = newTabScreen(tab.tabId)
        val chords = screen.state.shown().chords

        assertEquals(Instrument.entries, chords.instrumentOptions)
        assertEquals(ChordTuning.forInstrument(Instrument.Guitar), chords.tuningOptions)
        assertTrue(chords.simplify.showCustomize)

        screen.chooseInstrument(Instrument.SevenStringGuitar)
        assertEquals(Instrument.SevenStringGuitar, screen.state.shown().chords.instrument)
    }

    @Test
    fun tunerCalibrationAndAdvancedSettingsAreFree() = app.scenario {
        assertTrue(newAdvancedSettings().state.shown().showProSettings)
        val tuner = newTuner()
        assertTrue(tuner.state.shown().showA4)
        tuner.setA4(432.0)
        assertEquals(432.0, newTuner().state.shown().a4Hz, 0.0)
    }

    @Test
    fun theTuningPickerListsAllInstrumentsAndTunings() = app.scenario {
        val picker = newTuningPicker(TunerInstrument.Guitar).state.shown()

        assertTrue(picker.shows(TunerInstrument.Guitar7))
        assertTrue(picker.shows(TunerInstrument.BaritoneGuitar))
        assertTrue(picker.showCustomTunings)
        assertEquals(TuningPresets.forInstrument(TunerInstrument.Guitar), picker.presetsFor(TunerInstrument.Guitar))
    }

    @Test
    fun playlistsCantBeShared() = app.scenario {
        newHome().createPlaylist("Gig")
        val playlist = newHome().state.shown().playlists.single { it.title == "Gig" }

        assertFalse(newPlaylistScreen(playlist.playlistId).state.shown().canShare)
    }

    @Test
    fun searchStartsTheEditorInTheApp() = app.scenario {
        assertNull(newSearch("wonder wall").state.shown().createTabOnWebUrl)
    }

    @Test
    fun notesCanBeSavedEditedAndRemovedOffline() = app.scenario {
        val tabId = backend.addTab("Wonderwall", "Oasis").tabId
        val tab = newTabScreen(tabId)
        disconnect()
        tab.saveNote("Capo 2")
        settle()
        close(tab)

        val reopened = newTabScreen(tabId)
        assertEquals("Capo 2", reopened.state.shown().myNote)
        reopened.saveNote("Capo 3")
        settle()
        close(reopened)

        val edited = newTabScreen(tabId)
        assertEquals("Capo 3", edited.state.shown().myNote)
        edited.saveNote(" ")
        settle()
        close(edited)
        assertNull(newTabScreen(tabId).state.shown().myNote)
    }

    @Test
    fun offlineStarsDoNotChangeThePublicAverage() = app.scenario {
        val public = backend.addTab("Wonderwall", "Oasis", votes = 7, rating = 4.5)
        val tab = newTabScreen(public.tabId)
        disconnect()
        tab.rate(1)
        settle()
        close(tab)

        val reopened = newTabScreen(public.tabId).state.shown()
        assertEquals(1, reopened.myRating)
        assertEquals(7, reopened.tab?.votes)
        assertEquals(4.5, requireNotNull(reopened.tab).rating, 0.0)
    }

    @Test
    fun anOfflineSongCanBeReopenedEditedVersionedAndDeleted() = app.scenario {
        val id = createOfflineTab()
        val tab = newTabScreen(id)
        val original = requireNotNull(tab.state.shown().tab)
        assertEquals("Campfire Song", original.songName)
        assertEquals("Local Band", original.artistName)
        assertEquals("{ch:G}First verse", original.content)
        assertTrue(tab.state.shown().canEditOwn)
        assertFalse(tab.state.shown().canShareTab)

        val editor = newEditOwnTab(original.songId, id)
        editor.typeContent("{ch:C}Changed verse")
        editor.submitTab()
        assertEquals(LoadingState.Success, editor.state.shown().submissionStatus)
        assertEquals("{ch:C}Changed verse", tab.state.shown().tab?.content)

        val newVersion = newCreateTab(original.songId, startingTabId = id)
        assertEquals("{ch:C}Changed verse", newVersion.state.shown().content)
        newVersion.typeContent("{ch:D}Another version")
        newVersion.difficultyUpdated(TabDifficulty.intermediate)
        newVersion.submitTab()
        val submitted = newVersion.state.shown()
        assertEquals(LoadingState.Success, submitted.submissionStatus)
        val versionId = requireNotNull(submitted.createdTabId)
        assertTrue(id != versionId)
        val version = requireNotNull(newTabScreen(versionId).state.shown().tab)
        assertEquals(original.songId, version.songId)
        assertEquals(TabDifficulty.intermediate.name, version.difficulty)

        tab.deleteTab()
        assertTrue(tab.state.shown().isTabDeleted)
        assertTrue(newHome().state.shown().favorites.songs.none { it.tab.tabId == id })
        assertEquals("{ch:D}Another version", newTabScreen(versionId).state.shown().tab?.content)
    }

    @Test
    fun lowStorageDoesNotClearAnAuthoredTabThatIsNeitherFavoritedNorOpen() = app.scenario {
        val id = createOfflineTab()
        val tab = newTabScreen(id)
        tab.tapFavorite()
        assertFalse(tab.state.shown().isFavorite)
        close(tab)
        foregroundWithLowStorage()
        assertEquals("{ch:G}First verse", newTabScreen(id).state.shown().tab?.content)
    }

    @Test
    fun playlistsAreNeitherUploadedNorDownloadedForTheLocalUser() = app.scenario {
        remotePlaylists.createOnAnotherDevice(LocalAccountAuth.UID, "From another device", emptyList())
        val home = newHome()
        home.createPlaylist("This device")
        assertTrue(home.state.shown().playlists.any { it.title == "This device" })
        assertFalse(home.state.shown().playlists.any { it.title == "From another device" })
        assertFalse("This device" in remotePlaylists.playlistTitles(LocalAccountAuth.UID))
    }

    private fun TestApp.createOfflineTab(): String {
        disconnect()
        val editor = newCreateTab()
        editor.newSongUpdated("Campfire Song", "Local Band", SongGenre.Other)
        settle()
        editor.newSongPicked()
        editor.typeContent("{ch:G}First verse")
        editor.difficultyUpdated(TabDifficulty.novice)
        editor.tuningUpdated(TabTuning.Standard)
        editor.submitTab()
        assertEquals(LoadingState.Success, editor.state.shown().submissionStatus)
        return requireNotNull(editor.state.shown().createdTabId)
    }

    @Test
    fun aPlaylistSharedWithALinkOpensWithoutMentioningPro() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        val shareId = remotePlaylists.shareFromAnotherAccount("bob", "Bob's gig", mapOf(tab.tabId to ("Wonderwall" to "Oasis")))

        val state = newSharedPlaylist(shareId).state.shown()

        val loaded = state.status as SharedPlaylistUiState.Status.Loaded
        assertEquals("Bob's gig", loaded.playlist.title)
        assertFalse(state.showSharedByPro)
    }

    @Test
    fun aPrivatePlaylistShowsNotFoundSayingItMayBePrivate() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        val shareId = remotePlaylists.shareFromAnotherAccount("bob", "Bob's gig", mapOf(tab.tabId to ("Wonderwall" to "Oasis")))
        remotePlaylists.stopSharingFromAnotherAccount(shareId)

        val state = newSharedPlaylist(shareId).state.shown()

        assertEquals(SharedPlaylistUiState.Status.NotFound, state.status)
        assertTrue(state.notFoundMayBePrivate)
    }

    @Test
    fun anInviteLinkOpensWithoutTheSheetToJoin() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        val shareId = remotePlaylists.shareFromAnotherAccount("bob", "Bob's gig", mapOf(tab.tabId to ("Wonderwall" to "Oasis")))
        remotePlaylists.stopSharingFromAnotherAccount(shareId)

        val playlistInvite = SharingRules.inviteLink(SharingRules.Target.Playlist, shareId, SharingRules.newSecret())
        assertNull(joinSheetFor(playlistInvite))
        assertEquals(SharedPlaylistUiState.Status.NotFound, newSharedPlaylist(shareId).state.shown().status)

        val tabInvite = SharingRules.inviteLink(SharingRules.Target.Tab, "private-tab", SharingRules.newSecret())
        assertNull(joinSheetFor(tabInvite))
    }
}

/**
 * The full edition shows everything that needs an account, as it always has
 */
@RunWith(RobolectricTestRunner::class)
class FullEditionTest {
    @get:Rule
    val app = TestApp()

    @Test
    fun theHomeMenuHasTheAccountAndCreatesTabsInTheApp() = app.scenario {
        val home = newHome().state.shown()

        assertTrue(home.showAccount)
        assertTrue(home.showImportTab)
        assertNull(home.createTabOnWebUrl)
        assertFalse(home.sendsFeedbackByEmail)
        assertTrue(home.showLeaveReview)
    }

    @Test
    fun theTabScreenHasRatingNotesImportAndEditing() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        signIn("alice")

        val state = newTabScreen(tab.tabId).state.shown()

        assertTrue(state.showRating)
        assertTrue(state.canRate)
        assertTrue(state.showNote)
        assertTrue(state.showImport)
        assertFalse(state.reportsProblemsByEmail)
        assertNull(state.newVersionOnWebUrl)
        assertNull(state.suggestFixOnWebUrl)
    }

    @Test
    fun privateTabsAreSharedWithPeople() = app.scenario {
        signIn("alice")
        val tab = backend.addPrivateTab(songName = "Secret Song", author = "alice")

        val state = newTabScreen(tab.tabId).state.shown()

        assertTrue(state.sharesPrivateTab)
        assertFalse(state.showRating)  // private tabs aren't rated
    }

    @Test
    fun proInstrumentsTuningsAndSettingsAreShown() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        val chords = newTabScreen(tab.tabId).state.shown().chords
        assertEquals(Instrument.entries, chords.instrumentOptions)
        assertEquals(ChordTuning.forInstrument(Instrument.Guitar), chords.tuningOptions)
        assertTrue(chords.simplify.showCustomize)

        assertTrue(newAdvancedSettings().state.shown().showProSettings)
        assertTrue(newTuner().state.shown().showA4)

        val picker = newTuningPicker(TunerInstrument.Guitar).state.shown()
        assertTrue(picker.shows(TunerInstrument.Guitar7))
        assertEquals(TuningPresets.forInstrument(TunerInstrument.Guitar), picker.presetsFor(TunerInstrument.Guitar))
        assertTrue(picker.showCustomTunings)
        assertEquals(TuningPresets.forInstrument(TunerInstrument.Guitar).size, picker.tuningCount(TunerInstrument.Guitar))
    }

    @Test
    fun playlistsCanBeShared() = app.scenario {
        newHome().createPlaylist("Gig")
        val playlist = newHome().state.shown().playlists.single { it.title == "Gig" }

        assertTrue(newPlaylistScreen(playlist.playlistId).state.shown().canShare)
    }

    @Test
    fun searchAddsSongsInTheApp() = app.scenario {
        assertNull(newSearch("wonder wall").state.shown().createTabOnWebUrl)
    }

    @Test
    fun aPlaylistSharedWithALinkSaysAProUserSharedIt() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        val shareId = remotePlaylists.shareFromAnotherAccount("bob", "Bob's gig", mapOf(tab.tabId to ("Wonderwall" to "Oasis")))

        val state = newSharedPlaylist(shareId).state.shown()

        assertTrue(state.status is SharedPlaylistUiState.Status.Loaded)
        assertTrue(state.showSharedByPro)
    }

    @Test
    fun aPrivatePlaylistShowsTheUsualNotFound() = app.scenario {
        val tab = backend.addTab("Wonderwall", "Oasis")
        val shareId = remotePlaylists.shareFromAnotherAccount("bob", "Bob's gig", mapOf(tab.tabId to ("Wonderwall" to "Oasis")))
        remotePlaylists.stopSharingFromAnotherAccount(shareId)

        val state = newSharedPlaylist(shareId).state.shown()

        assertEquals(SharedPlaylistUiState.Status.NotFound, state.status)
        assertFalse(state.notFoundMayBePrivate)
    }

    @Test
    fun anInviteLinkOffersToJoin() = app.scenario {
        val playlistInvite = SharingRules.inviteLink(SharingRules.Target.Playlist, "bobs-gig", SharingRules.newSecret())
        assertNotNull(joinSheetFor(playlistInvite))

        val tabInvite = SharingRules.inviteLink(SharingRules.Target.Tab, "private-tab", SharingRules.newSecret())
        assertNotNull(joinSheetFor(tabInvite))
    }
}
