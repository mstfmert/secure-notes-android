package io.github.mstfmert.securenotes.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.mstfmert.securenotes.core.ApplicationScope
import io.github.mstfmert.securenotes.core.Clock
import io.github.mstfmert.securenotes.data.NoteRepository
import io.github.mstfmert.securenotes.data.PeerRepository
import io.github.mstfmert.securenotes.data.RoomNoteRepository
import io.github.mstfmert.securenotes.data.RoomPeerRepository
import io.github.mstfmert.securenotes.data.SettingsRepository
import io.github.mstfmert.securenotes.data.SharedPrefsSettingsRepository
import io.github.mstfmert.securenotes.data.db.AppDatabase
import io.github.mstfmert.securenotes.data.db.NoteDao
import io.github.mstfmert.securenotes.data.db.PeerDao
import io.github.mstfmert.securenotes.security.AndroidKeystoreKeyWrapper
import io.github.mstfmert.securenotes.security.IdentityKeyProvider
import io.github.mstfmert.securenotes.security.KeyWrapper
import io.github.mstfmert.securenotes.security.KeystoreIdentityKeyProvider
import io.github.mstfmert.securenotes.security.WrappedSecretStore
import io.github.mstfmert.securenotes.share.ShareSessionManager
import io.github.mstfmert.securenotes.share.transport.NearbyConnectionsTransport
import io.github.mstfmert.securenotes.share.transport.PeerTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val KEYSTORE_ALIAS = "securenotes.master.v1"
    private const val DB_PASSPHRASE_SIZE = 32

    @Provides @Singleton
    fun provideClock(): Clock = Clock.System

    @Provides @Singleton @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides @Singleton
    fun provideKeyWrapper(): KeyWrapper = AndroidKeystoreKeyWrapper(KEYSTORE_ALIAS)

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context, wrapper: KeyWrapper): AppDatabase {
        val store = WrappedSecretStore(File(context.noBackupFilesDir, "keys/db.key"), wrapper)
        val passphrase = store.getOrCreate(DB_PASSPHRASE_SIZE)
        return AppDatabase.encrypted(context, passphrase).also { passphrase.fill(0) }
    }

    @Provides fun provideNoteDao(db: AppDatabase): NoteDao = db.noteDao()

    @Provides fun providePeerDao(db: AppDatabase): PeerDao = db.peerDao()

    @Provides @Singleton
    fun provideIdentityKeyProvider(@ApplicationContext context: Context, wrapper: KeyWrapper): IdentityKeyProvider =
        KeystoreIdentityKeyProvider(WrappedSecretStore(File(context.noBackupFilesDir, "keys/identity.key"), wrapper))

    @Provides @Singleton
    fun provideSettings(@ApplicationContext context: Context): SettingsRepository = SharedPrefsSettingsRepository(context)

    @Provides @Singleton
    fun providePeerTransport(@ApplicationContext context: Context): PeerTransport = NearbyConnectionsTransport(context)

    @Provides @Singleton
    fun provideShareSessionManager(
        transport: PeerTransport,
        identity: IdentityKeyProvider,
        notes: NoteRepository,
        peers: PeerRepository,
        clock: Clock,
        @ApplicationScope scope: CoroutineScope,
        settings: SettingsRepository,
    ): ShareSessionManager = ShareSessionManager(transport, identity, notes, peers, clock, scope) { settings.displayName.value }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindNoteRepository(impl: RoomNoteRepository): NoteRepository

    @Binds abstract fun bindPeerRepository(impl: RoomPeerRepository): PeerRepository
}
