package dz.estin.registre

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dz.estin.registre.admin.AdminJustificationScreen
import dz.estin.registre.auth.LoginScreen
import dz.estin.registre.auth.LoginState
import dz.estin.registre.core.files.Documents
import dz.estin.registre.core.network.Absence
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.DecisionRequest
import dz.estin.registre.core.network.DemoRole
import dz.estin.registre.core.network.Justification
import dz.estin.registre.core.network.Page
import dz.estin.registre.core.network.RegistreApi
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.network.RosterRow
import dz.estin.registre.core.network.ServerConfig
import dz.estin.registre.core.network.SessionDetail
import dz.estin.registre.core.session.KeystoreTokenCipher
import dz.estin.registre.core.session.SessionStore
import dz.estin.registre.core.ui.RegistreTheme
import dz.estin.registre.student.JustifyScreen
import dz.estin.registre.teacher.TeacherSessionScreen
import java.io.File
import java.lang.reflect.Proxy
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val calls = mutableListOf<Pair<String, List<Any?>>>()

    @After fun close() = scope.cancel()

    /** An API whose answers are given by method name; every call is recorded. */
    private fun api(vararg answers: Pair<String, (List<Any?>) -> Any>): ApiCaller {
        val byName = mapOf(*answers)
        val fake = Proxy.newProxyInstance(RegistreApi::class.java.classLoader, arrayOf(RegistreApi::class.java)) { _, method, args ->
            val values = args.orEmpty().toList().dropLast(1) // the last one is the coroutine continuation
            synchronized(calls) { calls += method.name to values }
            byName.getValue(method.name)(values)
        } as RegistreApi
        val file = File(context.cacheDir, "test-${UUID.randomUUID()}.preferences_pb")
        val sessions = SessionStore(PreferenceDataStoreFactory.create(scope = scope) { file }, KeystoreTokenCipher(), "https://t.test", scope)
        return ApiCaller(fake, sessions)
    }

    private fun called(name: String) = synchronized(calls) { calls.filter { it.first == name }.map { it.second } }
    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun demo_button_signs_in_with_its_role() {
        var chosen: Role? = null
        val config = ServerConfig("ESTIN", demoRoles = listOf(DemoRole(Role.TEACHER, "Enseignant", "Séances")))
        compose.setContent {
            RegistreTheme { LoginScreen(LoginState(config, connecting = false), "https://t.test", {}, { chosen = it }, {}, { false }) }
        }
        compose.onAllNodesWithText("Se connecter avec Google").assertCountEquals(0)
        compose.onNodeWithText("Enseignant").performScrollTo().performClick()
        assertEquals(Role.TEACHER, chosen)
    }

    @Test
    fun an_invalid_server_address_is_explained() {
        compose.setContent {
            RegistreTheme { LoginScreen(LoginState(connecting = false), "https://t.test", {}, {}, {}, { false }) }
        }
        compose.onNodeWithText("Serveur : t.test").performScrollTo().performClick()
        compose.onNodeWithText("Enregistrer").performClick()
        compose.onNodeWithText("Adresse invalide", substring = true).assertIsDisplayed()
    }

    @Test
    fun a_justification_needs_an_absence_and_a_reason() {
        val absence = Absence(4, "2026-12-21", "08:00", "Algorithmique", "absent", "Absent", canJustify = true)
        val sent = Justification(9, "pending", "En attente", "Grippe", createdAt = "2026-12-24T20:30:00Z")
        val api = api("studentAbsences" to { Page(listOf(absence)) }, "submitJustification" to { sent })
        var done = false
        compose.setContent { RegistreTheme { JustifyScreen(api, Documents(context)) { done = true } } }
        waitForText("Algorithmique")
        val send = "Envoyer à l'administration"
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(send))
        compose.onNodeWithText(send).assertIsNotEnabled()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Algorithmique"))
        compose.onNodeWithText("Algorithmique").performClick()
        compose.onNodeWithText("Motif").performTextInput("Grippe")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(send))
        compose.onNodeWithText(send).performClick()
        compose.waitUntil(5_000) { done }
        assertEquals(1, called("submitJustification").size)
    }

    private fun session(status: String, label: String, canClose: Boolean) = SessionDetail(
        7, "2026-12-24", "08:00", "10:00", status, label, subject = "Algorithmique", group = "G1", room = "A1", canClose = canClose,
        roster = listOf(RosterRow(1, "Sara Benali", if (canClose) null else "absent", if (canClose) "Non pointé" else "Absent")),
    )

    @Test
    fun closing_a_session_asks_first() {
        val api = api(
            "teacherSession" to { session("open", "Ouverte", canClose = true) },
            "closeSession" to { session("closed", "Réalisée", canClose = false) },
        )
        compose.setContent { RegistreTheme { TeacherSessionScreen(api, 7) } }
        waitForText("Clôturer la séance")
        compose.onNodeWithText("Clôturer la séance").performClick()
        compose.onNodeWithText("Retour").performClick()
        assertEquals(0, called("closeSession").size)
        compose.onNodeWithText("Clôturer la séance").performClick()
        compose.onNodeWithText("Clôturer").performClick()
        waitForText("Réalisée")
        assertEquals(listOf(listOf<Any?>(7L)), called("closeSession"))
        compose.onAllNodesWithText("Clôturer la séance").assertCountEquals(0)
    }

    @Test
    fun a_refusal_must_be_explained() {
        fun item(status: String, label: String) = Justification(3, status, label, "Grippe", createdAt = "2026-12-24T20:30:00Z", student = "Sara Benali")
        val api = api("adminJustification" to { item("pending", "En attente") }, "decide" to { item("refused", "Refusée") })
        compose.setContent { RegistreTheme { AdminJustificationScreen(api, Documents(context), 3) } }
        waitForText("Refuser")
        compose.onNodeWithText("Refuser").assertIsNotEnabled()
        compose.onNodeWithText("Observation").performTextInput("Certificat manquant")
        compose.onNodeWithText("Refuser").performClick()
        waitForText("Refusée")
        assertEquals(listOf(listOf<Any?>(3L, DecisionRequest("refuse", "Certificat manquant"))), called("decide"))
    }

    @Test
    fun keystore_cipher_round_trip() {
        val cipher = KeystoreTokenCipher()
        val encrypted = cipher.encrypt("jeton")
        assertEquals("jeton", cipher.decrypt(encrypted))
        assertNull(cipher.decrypt("illisible"))
        assertNull(cipher.decrypt(encrypted.reversed()))
    }
}
