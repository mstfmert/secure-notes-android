package io.github.mstfmert.securenotes.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PeerRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomPeerRepository
    private val key = "11".repeat(32)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomPeerRepository(db.peerDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun recordSeenCreatesAnUnverifiedPeer() = runTest {
        val peer = repository.recordSeen(key, "Pixel", now = 10)
        assertThat(peer.verified).isFalse()
        assertThat(peer.firstSeenAt).isEqualTo(10)
        assertThat(repository.observePeers().first()).hasSize(1)
    }

    @Test
    fun recordSeenKeepsVerificationAndFirstSeen() = runTest {
        repository.recordSeen(key, "Pixel", now = 10)
        repository.setVerified(key, true)
        val again = repository.recordSeen(key, "Pixel 9", now = 50)
        assertThat(again.verified).isTrue()
        assertThat(again.firstSeenAt).isEqualTo(10)
        assertThat(again.lastSeenAt).isEqualTo(50)
        assertThat(again.displayName).isEqualTo("Pixel 9")
    }

    @Test
    fun findVerifiedByNameIgnoresUnverifiedPeers() = runTest {
        repository.recordSeen(key, "Deniz", now = 1)
        assertThat(repository.findVerifiedByName("Deniz")).isEmpty()
        repository.setVerified(key, true)
        assertThat(repository.findVerifiedByName("Deniz")).hasSize(1)
    }

    @Test
    fun forgetRemovesThePeer() = runTest {
        repository.recordSeen(key, "Pixel", now = 1)
        repository.forget(key)
        assertThat(repository.get(key)).isNull()
    }
}
