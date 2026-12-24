package dz.estin.registre.core.network

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface RegistreApi {
    @GET("config/") suspend fun config(): ServerConfig
    @POST("auth/nonce/") suspend fun nonce(): Nonce
    @POST("auth/google/") suspend fun signInWithGoogle(@Body body: GoogleRequest): SignedIn
    @POST("auth/demo/") suspend fun signInDemo(@Body body: DemoRequest): SignedIn
    @POST("auth/logout/") suspend fun signOut()

    @GET("me/") suspend fun me(): Me
    @GET("notifications/") suspend fun notifications(@Query("cursor") cursor: String?): Page<NotificationItem>
    @POST("notifications/{id}/read/") suspend fun readNotification(@Path("id") id: Long)
    @POST("notifications/read-all/") suspend fun readAllNotifications()
    @Streaming
    @GET("justifications/{id}/document/") suspend fun document(@Path("id") id: Long): ResponseBody

    @GET("student/summary/") suspend fun studentSummary(): StudentSummary
    @GET("student/absences/")
    suspend fun studentAbsences(@Query("cursor") cursor: String?, @Query("eligible") eligible: Int? = null): Page<Absence>
    @GET("student/justifications/") suspend fun studentJustifications(@Query("cursor") cursor: String?): Page<Justification>
    @Multipart
    @POST("student/justifications/")
    suspend fun submitJustification(@Part parts: List<MultipartBody.Part>): Justification

    @GET("teacher/sessions/") suspend fun teacherSessions(): TeacherSessions
    @GET("teacher/sessions/{id}/") suspend fun teacherSession(@Path("id") id: Long): SessionDetail
    @POST("teacher/sessions/{id}/close/") suspend fun closeSession(@Path("id") id: Long): SessionDetail

    @GET("admin/dashboard/") suspend fun dashboard(): Dashboard
    @GET("admin/sessions/")
    suspend fun adminSessions(
        @Query("cursor") cursor: String?,
        @Query("status") status: String? = null,
        @Query("date_to") dateTo: String? = null,
    ): Page<SessionItem>
    @GET("admin/sessions/{id}/") suspend fun adminSession(@Path("id") id: Long): SessionDetail
    @POST("admin/sessions/{id}/cancel/") suspend fun cancelSession(@Path("id") id: Long): SessionDetail
    @POST("admin/sessions/{id}/makeup/")
    suspend fun planMakeup(@Path("id") id: Long, @Body body: MakeupRequest): SessionDetail
    @POST("admin/sessions/{id}/corrections/")
    suspend fun correctAttendance(@Path("id") id: Long, @Body body: CorrectionRequest): SessionDetail
    @GET("admin/justifications/")
    suspend fun adminJustifications(@Query("cursor") cursor: String?, @Query("status") status: String): Page<Justification>
    @GET("admin/justifications/{id}/") suspend fun adminJustification(@Path("id") id: Long): Justification
    @POST("admin/justifications/{id}/decision/")
    suspend fun decide(@Path("id") id: Long, @Body body: DecisionRequest): Justification
    @GET("admin/absences/")
    suspend fun ledger(@Query("cursor") cursor: String?, @Query("at_threshold") atThreshold: Int? = null): Page<LedgerRow>
    @GET("admin/alerts/") suspend fun alerts(@Query("cursor") cursor: String?): Page<Alert>
    @GET("admin/hours/")
    suspend fun hours(@Query("cursor") cursor: String?, @Query("granularity") granularity: String): Page<HourRow>
    @GET("admin/scans/")
    suspend fun scans(@Query("cursor") cursor: String?, @Query("refused") refused: Int? = null): Page<ScanItem>
}
