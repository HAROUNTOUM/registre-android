package dz.estin.registre.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Contract: docs/charte-api.md in the SCRUM repository. Names are snake_case on the wire (see ApiJson).

@Serializable
enum class Role {
    @SerialName("student") STUDENT,
    @SerialName("teacher") TEACHER,
    @SerialName("admin") ADMIN,
}

@Serializable
data class DemoRole(val role: Role, val label: String, val hint: String)

@Serializable
data class ServerConfig(
    val institution: String,
    val academicYear: String = "",
    val googleClientId: String? = null,
    val googleDomain: String = "",
    val demoRoles: List<DemoRole> = emptyList(),
)

@Serializable data class Nonce(val nonce: String)
@Serializable data class DemoRequest(val role: Role, val device: String)
@Serializable data class GoogleRequest(val idToken: String, val nonce: String, val device: String)

@Serializable
data class Me(
    val id: Long,
    val name: String,
    val email: String = "",
    val role: Role,
    val group: String? = null,
    val matricule: String? = null,
    val unreadNotifications: Int = 0,
)

@Serializable data class SignedIn(val token: String, val user: Me)

@Serializable
data class Page<T>(val items: List<T>, val nextCursor: String? = null)

@Serializable
data class NotificationItem(val id: Long, val title: String, val body: String, val createdAt: String, val read: Boolean)

@Serializable
data class SubjectStats(
    val subject: String,
    val held: Int,
    val present: Int,
    val unjustified: Int,
    val justified: Int,
    val absences: Int,
    val threshold: Int,
    val atThreshold: Boolean,
)

@Serializable
data class Absence(
    val id: Long,
    val date: String,
    val start: String,
    val subject: String,
    val status: String,
    val statusLabel: String,
    val canJustify: Boolean = false,
)

@Serializable
data class StudentSummary(val threshold: Int, val subjects: List<SubjectStats>, val recentAbsences: List<Absence>)

@Serializable
data class Justification(
    val id: Long,
    val status: String,
    val statusLabel: String,
    val reason: String,
    val observation: String = "",
    val createdAt: String,
    val decidedAt: String? = null,
    val hasDocument: Boolean = false,
    val student: String = "",
    val absences: List<Absence> = emptyList(),
)

@Serializable
data class SessionItem(
    val id: Long,
    val date: String,
    val start: String,
    val end: String,
    val status: String,
    val statusLabel: String,
    val makeup: Boolean = false,
    val subject: String,
    val group: String,
    val room: String,
    val teacher: String = "",
)

@Serializable
data class RosterRow(
    val studentId: Long,
    val name: String,
    val status: String? = null,
    val statusLabel: String,
    val late: Boolean = false,
    val manual: Boolean = false,
)

/** A session with its roster; the can* flags say which actions the server will accept. */
@Serializable
data class SessionDetail(
    val id: Long,
    val date: String,
    val start: String,
    val end: String,
    val status: String,
    val statusLabel: String,
    val makeup: Boolean = false,
    val subject: String,
    val group: String,
    val room: String,
    val teacher: String = "",
    val canClose: Boolean = false,
    val canCancel: Boolean = false,
    val canCorrect: Boolean = false,
    val roster: List<RosterRow> = emptyList(),
)

@Serializable
data class HourRow(
    val teacher: String,
    val period: String,
    val sessionsDone: Int,
    val plannedHours: Double,
    val doneHours: Double,
    val gap: Double,
    val upcomingHours: Double,
)

@Serializable
data class TeacherSessions(
    val today: String,
    val upcoming: List<SessionItem>,
    val recent: List<SessionItem>,
    val monthHours: HourRow? = null,
)

@Serializable data class Rate(val name: String, val total: Int, val rate: Int)

@Serializable
data class Dashboard(
    val students: Int,
    val teachers: Int,
    val groups: Int,
    val subjects: Int,
    val sessionsScheduled: Int,
    val sessionsDone: Int,
    val overallRate: Int,
    val unjustified: Int,
    val justified: Int,
    val pendingJustifications: Int,
    val alertCount: Int,
    val threshold: Int,
    val byGroup: List<Rate> = emptyList(),
    val bySubject: List<Rate> = emptyList(),
)

@Serializable
data class LedgerRow(
    val student: String,
    val group: String,
    val subject: String,
    val held: Int,
    val present: Int,
    val unjustified: Int,
    val justified: Int,
    val absences: Int,
    val atThreshold: Boolean,
)

@Serializable
data class Alert(val id: Long, val student: String, val subject: String, val absences: Int, val createdAt: String)

@Serializable
data class ScanItem(
    val id: Long,
    val at: String,
    val ok: Boolean,
    val code: String,
    val message: String = "",
    val user: String? = null,
    val reader: String? = null,
)

@Serializable data class MakeupRequest(val date: String, val start: String, val end: String)
@Serializable data class CorrectionRequest(val student: Long, val status: String, val reason: String)
@Serializable data class DecisionRequest(val decision: String, val observation: String)

@Serializable data class ErrorEnvelope(val error: ErrorBody)
@Serializable data class ErrorBody(val code: String, val message: String)
