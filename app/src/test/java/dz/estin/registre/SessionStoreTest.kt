package dz.estin.registre

import dz.estin.registre.core.network.Role
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val file by lazy { File(folder.root, "session.preferences_pb") }
    private val store by lazy { sessionStore(file, scope) }

    @After fun close() = scope.cancel()

    private suspend fun session() = store.state.filterNotNull().first { true }.session

    @Test
    fun `starts signed out on the default server`() = runBlocking {
        val state = store.state.filterNotNull().first()
        assertEquals("https://default.test", state.serverUrl)
        assertNull(state.session)
    }

    @Test
    fun `sign in keeps the token encrypted`() = runBlocking {
        store.signIn(signedIn(role = Role.TEACHER))
        val session = store.state.first { it?.session != null }!!.session!!
        assertEquals("secret-token", session.token)
        assertEquals(Role.TEACHER, session.role)
        assertFalse(file.readBytes().decodeToString().contains("secret-token"))
    }

    @Test
    fun `an old token's refusal does not close the new session`() = runBlocking {
        store.signIn(signedIn("new"))
        store.state.first { it?.session?.token == "new" }
        store.signOut(expectedToken = "old")
        assertEquals("new", session()?.token)
        store.signOut(expectedToken = "new")
        assertNull(store.state.first { it?.session == null }?.session)
    }

    @Test
    fun `changing server signs out, choosing the same one does not`() = runBlocking {
        store.signIn(signedIn())
        store.state.first { it?.session != null }
        store.changeServer("https://default.test")
        assertEquals("secret-token", session()?.token)
        store.changeServer("https://other.test")
        assertNull(store.state.first { it?.serverUrl == "https://other.test" }?.session)
    }
}
