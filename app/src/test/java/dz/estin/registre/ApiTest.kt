package dz.estin.registre

import dz.estin.registre.core.files.Preparation
import dz.estin.registre.core.files.PreparedDocument
import dz.estin.registre.core.network.ApiCaller
import dz.estin.registre.core.network.ApiError
import dz.estin.registre.core.network.ApiResult
import dz.estin.registre.core.network.DemoRequest
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.network.createApi
import dz.estin.registre.student.JustifyFormViewModel
import dz.estin.registre.student.justificationParts
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApiTest {
    @get:Rule val folder = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val server = MockWebServer()
    private val sessions by lazy { sessionStore(File(folder.root, "s.preferences_pb"), scope, server.url("/").toString().trimEnd('/')) }
    private val caller by lazy { ApiCaller(createApi { sessions.state.value?.connection() }, sessions) }

    @Before fun open() {
        server.start()
        runBlocking { sessions.state.first { it != null } }
    }

    @After fun close() {
        server.close()
        scope.cancel()
    }

    private fun answer(code: Int, body: String = "", type: String = "application/json") =
        server.enqueue(MockResponse.Builder().code(code).setHeader("Content-Type", type).body(body).build())

    private fun signIn() = runBlocking {
        sessions.signIn(signedIn())
        sessions.state.first { it?.session != null }
    }

    @Test
    fun `sends the token and reads snake_case`() = runBlocking {
        signIn()
        answer(200, """{"items":[{"id":3,"date":"2026-12-22","start":"08:00","subject":"Algorithmique","status":"absent","status_label":"Absent","can_justify":true}],"next_cursor":"abc","deadline_days":7}""")
        val result = caller.call { studentAbsences("xyz") } as ApiResult.Success
        assertTrue(result.value.items.single().canJustify)
        assertEquals("abc", result.value.nextCursor)
        val request = server.takeRequest()
        assertEquals("Bearer secret-token", request.headers["Authorization"])
        assertEquals("/api/v1/student/absences/?cursor=xyz", request.target)
    }

    @Test
    fun `sign in carries no token and writes the role in lower case`() = runBlocking {
        answer(200, """{"token":"t","user":{"id":1,"name":"Sara","role":"student","unread_notifications":2}}""")
        val result = caller.call { signInDemo(DemoRequest(Role.STUDENT, "Pixel")) } as ApiResult.Success
        assertEquals(2, result.value.user.unreadNotifications)
        val request = server.takeRequest()
        assertNull(request.headers["Authorization"])
        assertEquals("""{"role":"student","device":"Pixel"}""", request.body?.utf8())
    }

    @Test
    fun `empty 204 answers are a success`() = runBlocking {
        signIn()
        answer(204)
        assertTrue(caller.call { readAllNotifications() } is ApiResult.Success)
    }

    @Test
    fun `the server's own message reaches the user`() = runBlocking {
        signIn()
        answer(409, """{"error":{"code":"conflict","message":"Seule une séance ouverte peut être clôturée.","details":[]}}""")
        val result = caller.call { closeSession(1) } as ApiResult.Failure
        assertEquals(ApiError.Refused("conflict", "Seule une séance ouverte peut être clôturée."), result.error)
        assertNotNull(sessions.state.value?.session)
    }

    @Test
    fun `an expired token signs out`() = runBlocking {
        signIn()
        answer(401, """{"error":{"code":"unauthorized","message":"Session expirée.","details":[]}}""")
        caller.call { me() }
        assertNull(sessions.state.first { it?.session == null }?.session)
    }

    @Test
    fun `other failures are told apart`() = runBlocking {
        answer(404, "<html>", "text/html")
        assertEquals(ApiResult.Failure(ApiError.NotRegistre), caller.call { config() })
        answer(200, "<html>", "text/html")
        assertEquals(ApiResult.Failure(ApiError.NotRegistre), caller.call { config() })
        answer(502, "Bad gateway", "text/plain")
        assertEquals(ApiResult.Failure(ApiError.Server), caller.call { config() })
        server.close()
        assertEquals(ApiResult.Failure(ApiError.Offline), caller.call { config() })
    }

    @Test
    fun `a justification is sent as a form with its file`() = runBlocking {
        signIn()
        answer(201, """{"id":9,"status":"pending","status_label":"En attente","reason":"Malade","created_at":"2026-12-24T20:30:00Z"}""")
        val document = PreparedDocument("justificatif.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        val form = JustifyFormViewModel.Form(setOf(4L, 5L), " Malade ", Preparation.Ready(document))
        assertTrue(caller.call { submitJustification(justificationParts(form)) } is ApiResult.Success)
        val body = server.takeRequest().body!!.utf8()
        assertEquals(2, Regex("name=\"absences\"").findAll(body).count())
        assertTrue(body.contains("filename=\"justificatif.jpg\"") && body.contains("\r\nMalade\r\n"))
    }
}
