package io.github.mstfmert.securenotes.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.mstfmert.securenotes.ui.editor.NoteEditorRoute
import io.github.mstfmert.securenotes.ui.identity.IdentityRoute
import io.github.mstfmert.securenotes.ui.notes.NotesRoute
import io.github.mstfmert.securenotes.ui.share.NearbyShareRoute
import kotlinx.serialization.Serializable

@Serializable data object NotesDestination

@Serializable data class EditorDestination(val noteId: Long = NEW_NOTE)

@Serializable data class ShareDestination(val noteId: Long = NO_NOTE)

@Serializable data object IdentityDestination

const val NEW_NOTE = 0L
const val NO_NOTE = 0L

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = NotesDestination) {
        composable<NotesDestination> {
            NotesRoute(
                onOpenNote = { navController.navigate(EditorDestination(it)) },
                onNewNote = { navController.navigate(EditorDestination()) },
                onOpenShare = { navController.navigate(ShareDestination()) },
                onOpenIdentity = { navController.navigate(IdentityDestination) },
            )
        }
        composable<EditorDestination> {
            NoteEditorRoute(
                onBack = { navController.popBackStack() },
                onShare = { navController.navigate(ShareDestination(it)) },
            )
        }
        composable<ShareDestination> {
            NearbyShareRoute(onBack = { navController.popBackStack() })
        }
        composable<IdentityDestination> {
            IdentityRoute(onBack = { navController.popBackStack() })
        }
    }
}
