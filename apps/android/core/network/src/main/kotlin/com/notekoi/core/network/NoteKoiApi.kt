package com.notekoi.core.network

import com.notekoi.core.model.*
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class VerifyEmailRequest(val email: String, val code: String)

@Serializable
data class EmailRequest(val email: String)

@Serializable
data class ResetPasswordRequest(val email: String, val code: String, val newPassword: String)

@Serializable
data class LogoutRequest(val refreshToken: String? = null)

@Serializable
data class RegisterStudentRequest(
    val role: String = "STUDENT",
    val name: String,
    val email: String,
    val password: String,
    val collegeId: String,
    val departmentId: String,
    val sessionId: String,
    val regNo: String,
)

@Serializable
data class RegisterTeacherRequest(
    val role: String = "TEACHER",
    val name: String,
    val email: String,
    val password: String,
    val collegeId: String,
    val departmentIds: List<String>,
)

@Serializable
data class ResubmitProfileRequest(
    val collegeId: String? = null,
    val departmentId: String? = null,
    val sessionId: String? = null,
    val regNo: String? = null,
    val departmentIds: List<String>? = null,
)

@Serializable
data class EditResourceRequest(
    val title: String? = null,
    val description: String? = null,
    val tags: List<String>? = null,
    val resourceType: String? = null,
    val folderId: String? = null,
    val isProtected: Boolean? = null,
)

@Serializable
data class CreateFolderRequest(
    val name: String,
    val parentId: String? = null,
    val courseId: String? = null,
)

@Serializable
data class UpdateFolderRequest(
    val name: String? = null,
    val parentId: String? = null,
)

@Serializable
data class ShareResourcesRequest(
    val resourceIds: List<String>,
    val sessionIds: List<String>,
)

@Serializable
data class ReasonRequest(val reason: String)

@Serializable
data class ReportDecisionRequest(val note: String? = null)

@Serializable
data class VerificationCandidateItem(
    val profileId: String,
    val userId: String,
    val name: String,
    val email: String,
    val regNo: String? = null,
    val verificationStatus: String,
    val rejectedReason: String? = null,
    val college: EntityRef? = null,
    val departments: List<EntityRef> = emptyList(),
    val department: EntityRef? = null,
    val session: EntityRef? = null,
    val registeredAt: String? = null,
)

@Serializable
data class ReportItem(
    val id: String,
    val resourceId: String,
    val reason: String,
    val status: String,
    val createdAt: String,
    val resolvedAt: String? = null,
    val reporter: EntityRef? = null,
    val resolvedBy: EntityRef? = null,
    val resource: ReportResourceRef? = null,
)

@Serializable
data class ReportResourceRef(
    val id: String,
    val title: String,
    val audience: AudienceType? = null,
    val uploaderType: UploaderType? = null,
    val course: EntityRef? = null,
    val uploader: EntityRef? = null,
    val session: EntityRef? = null,
)

@Serializable
data class DeletionRequestItem(
    val id: String,
    val resourceId: String,
    val reason: String,
    val status: String,
    val createdAt: String,
    val decidedAt: String? = null,
    val requester: EntityRef? = null,
    val decidedBy: EntityRef? = null,
    val resource: DeletionResourceRef? = null,
)

@Serializable
data class DeletionResourceRef(
    val id: String,
    val title: String,
    val course: EntityRef? = null,
    val uploader: EntityRef? = null,
    val session: EntityRef? = null,
)

@Serializable
data class ModerationQueueItem(
    val id: String,
    val title: String,
    val description: String? = null,
    val tags: String? = null,
    val resourceType: String,
    val audience: AudienceType = AudienceType.COLLEGE,
    val state: ResourceState,
    val versionNo: Int? = null,
    val versionState: VersionState? = null,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val createdAt: String,
    val uploader: EntityRef,
    val course: EntityRef,
    val session: EntityRef? = null,
    val semester: String? = null,
    val category: String? = null,
    val isProtected: Boolean = false,
    val college: EntityRef? = null,
    val department: EntityRef? = null,
) {
    fun toResourceListItem(
        fallbackCollegeId: String = "",
        fallbackDepartment: EntityRef = EntityRef("", "Department"),
    ): ResourceListItem = ResourceListItem(
        id = id,
        title = title,
        description = description,
        tags = tags?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList(),
        resourceType = resourceType,
        audience = audience,
        isProtected = isProtected,
        state = state,
        uploaderType = UploaderType.STUDENT,
        collegeId = college?.id ?: fallbackCollegeId,
        sessionId = session?.id,
        semester = semester,
        category = category,
        createdAt = createdAt,
        updatedAt = createdAt,
        uploader = uploader,
        college = college,
        department = department ?: fallbackDepartment,
        course = course,
        session = session,
        versionNo = versionNo,
        latestVersionState = versionState,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
    )
}

@Serializable
data class ModerationHistoryItem(
    val id: String,
    val title: String,
    val description: String? = null,
    val tags: String? = null,
    val resourceType: String,
    val audience: AudienceType? = null,
    val state: ResourceState,
    val versionNo: Int? = null,
    val versionState: VersionState? = null,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val createdAt: String,
    val uploader: EntityRef,
    val course: EntityRef,
    val session: EntityRef? = null,
    val semester: String? = null,
    val category: String? = null,
    val decision: String,
    val decidedAt: String,
    val reason: String? = null,
)

@Serializable
data class BatchStudentItem(
    val profileId: String,
    val name: String,
    val regNo: String? = null,
    val department: EntityRef? = null,
    val session: EntityRef? = null,
    val role: String,
)

@Serializable
data class RoleSummaryItem(
    val id: String,
    val role: UserRoleType,
    val expiresAt: String? = null,
)

@Serializable
data class StudentDirectoryItem(
    val profileId: String,
    val userId: String,
    val name: String,
    val email: String,
    val regNo: String,
    val includeOtherColleges: Boolean = false,
    val college: EntityRef,
    val department: EntityRef,
    val session: EntityRef,
    val roles: List<RoleSummaryItem> = emptyList(),
)

@Serializable
data class TeacherDirectoryItem(
    val profileId: String,
    val userId: String,
    val name: String,
    val email: String,
    val college: EntityRef,
    val departments: List<EntityRef> = emptyList(),
    val roles: List<RoleSummaryItem> = emptyList(),
)

@Serializable
data class EscalationResourceRef(
    val id: String,
    val title: String,
    val audience: AudienceType? = null,
    val uploader: EntityRef? = null,
    val course: EntityRef? = null,
    val session: EntityRef? = null,
)

@Serializable
data class EscalationSourceRef(
    val id: String,
    val reason: String,
    val status: String,
)

@Serializable
data class EscalationItem(
    val id: String,
    val resourceId: String,
    val reportId: String? = null,
    val deletionRequestId: String? = null,
    val reason: String,
    val status: String,
    val createdAt: String,
    val resolvedAt: String? = null,
    val escalatedBy: EntityRef? = null,
    val assignedTo: EntityRef? = null,
    val resource: EscalationResourceRef? = null,
    val report: EscalationSourceRef? = null,
    val deletionRequest: EscalationSourceRef? = null,
)

@Serializable
data class CreateEscalationRequest(
    val reportId: String? = null,
    val deletionRequestId: String? = null,
    val reason: String,
)

@Serializable
data class DecideEscalationRequest(
    val decision: String,
    val reason: String? = null,
)

@Serializable
data class RoleAssignmentItem(
    val id: String,
    val userId: String,
    val name: String,
    val email: String,
    val role: UserRoleType,
    val scope: String,
    val appointmentType: String,
    val college: EntityRef? = null,
    val department: EntityRef? = null,
    val session: EntityRef? = null,
    val assignedAt: String,
    val expiresAt: String? = null,
)

@Serializable
data class AppointCrRequest(
    val userId: String,
    val collegeId: String,
    val departmentId: String,
    val sessionId: String,
    val role: String,
    val reason: String? = null,
)

@Serializable
data class AssignTeacherDepartmentsRequest(
    val departmentIds: List<String>,
)

@Serializable
data class SemesterItem(
    val id: String,
    val number: Int,
    val name: String,
)

@Serializable
data class RenameSemesterRequest(val name: String)

@Serializable
data class AuditActorRef(
    val id: String,
    val name: String,
    val email: String? = null,
)

@Serializable
data class AuditLogItem(
    val id: String,
    val action: String,
    val entityType: String = "SYSTEM",
    val entityId: String = "",
    val targetType: String? = null,
    val targetId: String? = null,
    val actorId: String? = null,
    val actor: AuditActorRef? = null,
    val justification: String? = null,
    val metadata: kotlinx.serialization.json.JsonElement? = null,
    val createdAt: String,
)

// Platform Admin DTOs
@Serializable
data class HealthStatusView(
    val database: String = "ok",
    val redis: String = "ok",
    val uptimeSeconds: Long = 0,
)

@Serializable
data class CollegeAdminItem(
    val id: String,
    val name: String,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val departmentCount: Int = 0,
    val studentCount: Int = 0,
)

@Serializable
data class CollegeDepartmentLink(
    val id: String,
    val name: String,
    val isActive: Boolean = true,
    val adoptedAt: String = "",
)

@Serializable
data class CollegeCounts(
    val students: Int = 0,
    val teachers: Int = 0,
)

@Serializable
data class CollegeDetailResponse(
    val college: CollegeAdminItem,
    val departments: List<CollegeDepartmentLink> = emptyList(),
    val counts: CollegeCounts = CollegeCounts(),
)

@Serializable
data class CreateCollegeRequest(val name: String)

@Serializable
data class UpdateCollegeRequest(
    val name: String? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class AdoptDepartmentRequest(val departmentId: String)

@Serializable
data class DropDepartmentResponse(val departmentId: String)

@Serializable
data class DepartmentAdminItem(
    val id: String,
    val name: String,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val collegeCount: Int = 0,
    val sessionCount: Int = 0,
    val courseCount: Int = 0,
    val studentCount: Int = 0,
)

@Serializable
data class CreateDepartmentRequest(val name: String)

@Serializable
data class UpdateDepartmentRequest(
    val name: String? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class SessionAdminItem(
    val id: String,
    val name: String,
    val startDate: String? = null,
    val endDate: String? = null,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val department: EntityRef? = null,
    val studentCount: Int = 0,
)

@Serializable
data class CreateSessionRequest(
    val departmentId: String,
    val name: String,
    val startDate: String? = null,
    val endDate: String? = null,
)

@Serializable
data class UpdateSessionRequest(
    val name: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class CourseAdminItem(
    val id: String,
    val name: String,
    val description: String? = null,
    val semester: Int? = null,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val resourceCount: Int = 0,
    val folderCount: Int = 0,
)

@Serializable
data class CreateCourseRequest(
    val departmentId: String,
    val name: String,
    val description: String? = null,
    val semester: Int? = null,
)

@Serializable
data class UpdateCourseRequest(
    val name: String? = null,
    val description: String? = null,
    val semester: Int? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class AddCatalogCourseRequest(
    val semesterId: String,
    val departmentId: String,
    val courseId: String? = null,
    val newCourseName: String? = null,
)

@Serializable
data class CatalogEntryCreated(
    val id: String,
    val semesterId: String,
    val courseId: String,
)

@Serializable
data class RenameCatalogCourseRequest(val name: String)

@Serializable
data class CatalogRenamedResponse(
    val id: String,
    val courseId: String,
    val courseName: String,
)

@Serializable
data class IdOnlyResponse(val id: String)

@Serializable
data class AppointSubAdminRequest(
    val userId: String,
    val collegeId: String,
    val emergency: Boolean = false,
    val expiresAt: String? = null,
    val reason: String? = null,
)

@Serializable
data class AdminUpdateResourceRequest(
    val justification: String,
    val title: String? = null,
    val description: String? = null,
    val tags: List<String>? = null,
    val resourceType: String? = null,
    val audience: String? = null,
    val state: String? = null,
)

@Serializable
data class AdminDeleteResourceRequest(val justification: String)

@Serializable
data class AdminResourceView(
    val id: String,
    val title: String,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val resourceType: String,
    val audience: String,
    val state: String,
    val uploaderId: String,
    val currentVersionId: String? = null,
    val deletedAt: String? = null,
    val createdAt: String,
    val updatedAt: String,
)

@Serializable
data class AdminOverrideResult(
    val resource: AdminResourceView,
    val action: String,
)

@Serializable
data class UpdateStudentProfileRequest(val includeOtherColleges: Boolean)

@Serializable
data class PublishResourceRequest(
    val audience: String,
    val sessionIds: List<String> = emptyList(),
)

@Serializable
data class CreateCategoryRequest(val name: String)

@Serializable
data class AddTeacherCourseRequest(
    val semesterId: String,
    val departmentId: String,
    val courseId: String,
)

@Serializable
data class FileReportRequest(val resourceId: String, val reason: String)

@Serializable
data class AddResourceGrantsRequest(val sessionIds: List<String>)

@Serializable
data class ChangeVisibilityRequest(val audience: String)

@Serializable
data class UpdateProfileRequest(val name: String)

interface NoteKoiApi {
    // Health
    @GET("/health")
    @Headers("No-Auth: true")
    suspend fun health(): ResponseBody

    @GET("/health")
    @Headers("No-Auth: true")
    suspend fun getHealth(): ApiEnvelope<HealthStatusView>

    // Auth
    @POST("/api/v1/auth/login")
    @Headers("No-Auth: true")
    suspend fun login(@Body body: LoginRequest): ApiEnvelope<LoginResponse>

    @POST("/api/v1/auth/register")
    @Headers("No-Auth: true")
    suspend fun registerStudent(@Body body: RegisterStudentRequest): ApiEnvelope<RegisterResponse>

    @POST("/api/v1/auth/register")
    @Headers("No-Auth: true")
    suspend fun registerTeacher(@Body body: RegisterTeacherRequest): ApiEnvelope<RegisterResponse>

    @POST("/api/v1/auth/verify-email")
    @Headers("No-Auth: true")
    suspend fun verifyEmail(@Body body: VerifyEmailRequest): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/auth/resend-verification")
    @Headers("No-Auth: true")
    suspend fun resendVerification(@Body body: EmailRequest): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/auth/forgot-password")
    @Headers("No-Auth: true")
    suspend fun forgotPassword(@Body body: EmailRequest): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/auth/reset-password")
    @Headers("No-Auth: true")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/auth/logout")
    suspend fun logout(@Body body: LogoutRequest): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/auth/me")
    suspend fun me(): ApiEnvelope<MeResponse>

    @POST("/api/v1/auth/upload-token")
    suspend fun uploadToken(): ApiEnvelope<UploadTokenResponse>

    // Users
    @PATCH("/api/v1/users/me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): ApiEnvelope<MeResponse>

    @PATCH("/api/v1/users/me/resubmit")
    suspend fun resubmitProfile(@Body body: ResubmitProfileRequest): ApiEnvelope<MeResponse>

    // Academic Lookups
    @GET("/api/v1/colleges")
    @Headers("No-Auth: true")
    suspend fun listColleges(): ApiEnvelope<List<EntityRef>>

    @GET("/api/v1/colleges/{id}/departments")
    @Headers("No-Auth: true")
    suspend fun listCollegeDepartments(@Path("id") collegeId: String): ApiEnvelope<List<EntityRef>>

    @GET("/api/v1/departments/{id}/sessions")
    @Headers("No-Auth: true")
    suspend fun listDepartmentSessions(@Path("id") departmentId: String): ApiEnvelope<List<EntityRef>>

    @GET("/api/v1/sessions")
    suspend fun listSessions(
        @Query("departmentId") departmentId: String? = null,
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): ApiEnvelope<List<EntityRef>>

    // Promotion Requests & Bulk Promote
    @POST("/api/v1/resources/{id}/promotion-requests")
    suspend fun createPromotionRequest(
        @Path("id") resourceId: String,
        @Body body: CreatePromotionRequestBody = CreatePromotionRequestBody(),
    ): ApiEnvelope<PromotionRequestItem>

    @GET("/api/v1/promotion-requests")
    suspend fun listPromotionRequests(
        @Query("status") status: String? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): ApiEnvelope<List<PromotionRequestItem>>

    @POST("/api/v1/promotion-requests/{id}/approve")
    suspend fun approvePromotionRequest(
        @Path("id") requestId: String,
    ): ApiEnvelope<PromotionRequestItem>

    @POST("/api/v1/promotion-requests/{id}/dismiss")
    suspend fun dismissPromotionRequest(
        @Path("id") requestId: String,
        @Body body: DismissPromotionRequestBody = DismissPromotionRequestBody(),
    ): ApiEnvelope<PromotionRequestItem>

    @POST("/api/v1/resources/promote/bulk")
    suspend fun bulkPromoteResources(
        @Body body: BulkPromoteRequest,
    ): ApiEnvelope<BulkPromoteResponse>

    // Push Notifications
    @POST("/api/v1/users/me/push-token")
    suspend fun registerPushToken(
        @Body body: RegisterPushTokenRequest,
    ): ApiEnvelope<Unit>

    @DELETE("/api/v1/users/me/push-token")
    suspend fun deletePushToken(
        @Query("token") token: String,
    ): ApiEnvelope<Unit>

    @GET("/api/v1/departments")
    @Headers("No-Auth: true")
    suspend fun listDepartments(
        @Query("collegeId") collegeId: String? = null,
        @Query("search") search: String? = null,
    ): ApiEnvelope<List<EntityRef>>

    @GET("/api/v1/courses")
    @Headers("No-Auth: true")
    suspend fun listCourses(
        @Query("departmentId") departmentId: String? = null,
        @Query("search") search: String? = null,
    ): ApiEnvelope<List<EntityRef>>

    // Resources
    @GET("/api/v1/resources")
    suspend fun listResources(
        @Query("keyword") keyword: String? = null,
        @Query("collegeId") collegeId: String? = null,
        @Query("departmentId") departmentId: String? = null,
        @Query("sessionId") sessionId: String? = null,
        @Query("courseId") courseId: String? = null,
        @Query("semesterCourseId") semesterCourseId: String? = null,
        @Query("categoryId") categoryId: String? = null,
        @Query("resourceType") resourceType: String? = null,
        @Query("audience") audience: String? = null,
        @Query("sort") sort: String? = "newest",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 12,
    ): ApiEnvelope<List<ResourceListItem>>

    @GET("/api/v1/resources/mine")
    suspend fun listMyResources(
        @Query("state") state: String? = null,
        @Query("folderId") folderId: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null,
        @Query("audience") audience: String? = null,
        @Query("resourceType") resourceType: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 12,
    ): ApiEnvelope<List<ResourceListItem>>

    @GET("/api/v1/resources/{id}")
    suspend fun getResource(@Path("id") id: String): ApiEnvelope<ResourceDetail>

    @GET("/api/v1/resources/{id}/stats")
    suspend fun getResourceStats(@Path("id") id: String): ApiEnvelope<ResourceStatsResponse>

    @GET("/api/v1/resources/{id}/versions")
    suspend fun getResourceVersions(@Path("id") id: String): ApiEnvelope<List<ResourceVersionView>>

    @Streaming
    @GET("/api/v1/resources/{id}/download")
    suspend fun downloadResource(
        @Path("id") id: String,
        @Query("versionNo") versionNo: Int? = null,
        @Query("intent") intent: String? = null,
    ): Response<ResponseBody>

    @POST("/api/v1/resources/uploads/init")
    suspend fun initUpload(
        @Header("Authorization") bearerToken: String,
        @Body body: InitUploadRequest,
    ): ApiEnvelope<InitUploadResponse>

    @POST("/api/v1/resources/uploads/complete")
    suspend fun completeUpload(
        @Header("Authorization") bearerToken: String,
        @Body body: CompleteUploadRequest,
    ): ApiEnvelope<ResourceDetail>

    @Multipart
    @POST("/api/v1/resources")
    suspend fun uploadResource(
        @Header("Authorization") bearerToken: String,
        @Part file: MultipartBody.Part,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
    ): ApiEnvelope<ResourceDetail>

    @PATCH("/api/v1/resources/{id}")
    suspend fun editResource(
        @Path("id") id: String,
        @Body body: EditResourceRequest,
    ): ApiEnvelope<ResourceDetail>

    @PATCH("/api/v1/resources/{id}")
    suspend fun editResourceRaw(
        @Path("id") id: String,
        @Body body: kotlinx.serialization.json.JsonObject,
    ): ApiEnvelope<ResourceDetail>

    @Multipart
    @POST("/api/v1/resources/{id}/versions")
    suspend fun uploadResourceVersion(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: String,
        @Part file: MultipartBody.Part,
    ): ApiEnvelope<ResourceDetail>

    @POST("/api/v1/resources/{id}/grants")
    suspend fun addResourceGrants(
        @Path("id") id: String,
        @Body body: AddResourceGrantsRequest,
    ): ApiEnvelope<ResourceDetail>

    @DELETE("/api/v1/resources/{id}/grants/{sessionId}")
    suspend fun revokeResourceGrant(
        @Path("id") id: String,
        @Path("sessionId") sessionId: String,
    ): ApiEnvelope<ResourceDetail>

    @POST("/api/v1/resources/{id}/promote")
    suspend fun promoteResource(@Path("id") id: String): ApiEnvelope<ResourceDetail>

    @PATCH("/api/v1/resources/{id}/visibility")
    suspend fun changeResourceVisibility(
        @Path("id") id: String,
        @Body body: ChangeVisibilityRequest,
    ): ApiEnvelope<ResourceDetail>

    @POST("/api/v1/resources/{id}/revoke-platform")
    suspend fun revokePlatformResource(@Path("id") id: String): ApiEnvelope<ResourceDetail>

    @DELETE("/api/v1/resources/{id}")
    suspend fun deleteResourceAsCr(@Path("id") id: String): ApiEnvelope<ResourceDetail>

    // Folders
    @GET("/api/v1/folders")
    suspend fun listFolders(): ApiEnvelope<List<FolderItem>>

    @POST("/api/v1/folders")
    suspend fun createFolder(@Body body: CreateFolderRequest): ApiEnvelope<FolderItem>

    @PATCH("/api/v1/folders/{id}")
    suspend fun updateFolder(
        @Path("id") id: String,
        @Body body: UpdateFolderRequest,
    ): ApiEnvelope<FolderItem>

    @DELETE("/api/v1/folders/{id}")
    suspend fun deleteFolder(@Path("id") id: String): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/resources/share")
    suspend fun bulkShareResources(@Body body: ShareResourcesRequest): ApiEnvelope<SimpleMessageResponse>

    // Notifications
    @GET("/api/v1/notifications")
    suspend fun listNotifications(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<NotificationItem>>

    @POST("/api/v1/notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): ApiEnvelope<SimpleMessageResponse>

    // Review (CR / Co-CR & Sub Admin)
    @GET("/api/v1/moderation/queue")
    suspend fun listModerationQueue(
        @Query("state") state: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<ModerationQueueItem>>

    @POST("/api/v1/moderation/resources/{id}/open")
    suspend fun openModeration(@Path("id") id: String): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/moderation/resources/{id}/approve")
    suspend fun approveResource(@Path("id") id: String): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/moderation/resources/{id}/reject")
    suspend fun rejectResource(@Path("id") id: String, @Body body: ReasonRequest): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/moderation/history")
    suspend fun listModerationHistory(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<ModerationHistoryItem>>

    @POST("/api/v1/moderation/escalations")
    suspend fun createEscalation(@Body body: CreateEscalationRequest): ApiEnvelope<EscalationItem>

    @GET("/api/v1/moderation/escalations")
    suspend fun listEscalations(
        @Query("status") status: String = "OPEN",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<EscalationItem>>

    @POST("/api/v1/moderation/escalations/{id}/decide")
    suspend fun decideEscalation(@Path("id") id: String, @Body body: DecideEscalationRequest): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/users/batch")
    suspend fun listBatchStudents(
        @Query("q") q: String? = null,
        @Query("limit") limit: Int = 100,
    ): ApiEnvelope<List<BatchStudentItem>>

    @GET("/api/v1/users/verification/students")
    suspend fun listPendingStudents(
        @Query("status") status: String = "PENDING_VERIFICATION",
        @Query("collegeId") collegeId: String? = null,
        @Query("departmentId") departmentId: String? = null,
        @Query("sessionId") sessionId: String? = null,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<VerificationCandidateItem>>

    @POST("/api/v1/users/verification/students/{profileId}/approve")
    suspend fun approveStudent(@Path("profileId") profileId: String): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/users/verification/students/{profileId}/reject")
    suspend fun rejectStudent(@Path("profileId") profileId: String, @Body body: ReasonRequest): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/users/verification/teachers")
    suspend fun listPendingTeachers(
        @Query("status") status: String = "PENDING_VERIFICATION",
        @Query("collegeId") collegeId: String? = null,
        @Query("departmentId") departmentId: String? = null,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<VerificationCandidateItem>>

    @POST("/api/v1/users/verification/teachers/{profileId}/approve")
    suspend fun approveTeacher(@Path("profileId") profileId: String): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/users/verification/teachers/{profileId}/reject")
    suspend fun rejectTeacher(@Path("profileId") profileId: String, @Body body: ReasonRequest): ApiEnvelope<SimpleMessageResponse>

    @PUT("/api/v1/users/teachers/{profileId}/departments")
    suspend fun assignTeacherDepartments(@Path("profileId") profileId: String, @Body body: AssignTeacherDepartmentsRequest): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/users/students")
    suspend fun listCollegeStudents(
        @Query("collegeId") collegeId: String? = null,
        @Query("departmentId") departmentId: String? = null,
        @Query("sessionId") sessionId: String? = null,
        @Query("q") q: String? = null,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<StudentDirectoryItem>>

    @GET("/api/v1/users/teachers")
    suspend fun listCollegeTeachers(
        @Query("collegeId") collegeId: String? = null,
        @Query("departmentId") departmentId: String? = null,
        @Query("q") q: String? = null,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<TeacherDirectoryItem>>

    @GET("/api/v1/users/roles")
    suspend fun listRoles(
        @Query("role") role: String? = null,
        @Query("collegeId") collegeId: String? = null,
        @Query("departmentId") departmentId: String? = null,
        @Query("sessionId") sessionId: String? = null,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<RoleAssignmentItem>>

    @POST("/api/v1/users/roles")
    suspend fun appointCr(@Body body: AppointCrRequest): ApiEnvelope<RoleAssignmentItem>

    @POST("/api/v1/users/roles/{roleId}/revoke")
    suspend fun revokeRole(@Path("roleId") roleId: String, @Body body: ReasonRequest): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/reports")
    suspend fun listReports(
        @Query("status") status: String = "PENDING",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<ReportItem>>

    @POST("/api/v1/reports/{id}/resolve")
    suspend fun resolveReport(
        @Path("id") id: String,
        @Body body: ReportDecisionRequest = ReportDecisionRequest(),
    ): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/reports/{id}/dismiss")
    suspend fun dismissReport(
        @Path("id") id: String,
        @Body body: ReportDecisionRequest = ReportDecisionRequest(),
    ): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/deletions/requests")
    suspend fun listDeletionRequests(
        @Query("status") status: String = "PENDING",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<DeletionRequestItem>>

    @POST("/api/v1/deletions/requests/{id}/approve")
    suspend fun approveDeletionRequest(@Path("id") id: String): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/deletions/requests/{id}/deny")
    suspend fun denyDeletionRequest(
        @Path("id") id: String,
        @Body body: ReasonRequest,
    ): ApiEnvelope<SimpleMessageResponse>

    // Platform Admin
    @GET("/api/v1/colleges")
    suspend fun listAdminColleges(
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): ApiEnvelope<List<CollegeAdminItem>>

    @GET("/api/v1/colleges/{id}")
    suspend fun getCollegeDetail(@Path("id") id: String): ApiEnvelope<CollegeDetailResponse>

    @POST("/api/v1/colleges")
    suspend fun createCollege(@Body body: CreateCollegeRequest): ApiEnvelope<CollegeAdminItem>

    @PATCH("/api/v1/colleges/{id}")
    suspend fun updateCollege(
        @Path("id") id: String,
        @Body body: UpdateCollegeRequest,
    ): ApiEnvelope<CollegeAdminItem>

    @DELETE("/api/v1/colleges/{id}")
    suspend fun deleteCollege(@Path("id") id: String): ApiEnvelope<CollegeAdminItem>

    @POST("/api/v1/colleges/{id}/departments")
    suspend fun adoptDepartment(
        @Path("id") collegeId: String,
        @Body body: AdoptDepartmentRequest,
    ): ApiEnvelope<CollegeDepartmentLink>

    @DELETE("/api/v1/colleges/{id}/departments/{departmentId}")
    suspend fun removeCollegeDepartment(
        @Path("id") collegeId: String,
        @Path("departmentId") departmentId: String,
    ): ApiEnvelope<DropDepartmentResponse>

    @GET("/api/v1/departments")
    suspend fun listAdminDepartments(
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("collegeId") collegeId: String? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): ApiEnvelope<List<DepartmentAdminItem>>

    @POST("/api/v1/departments")
    suspend fun createDepartment(@Body body: CreateDepartmentRequest): ApiEnvelope<DepartmentAdminItem>

    @PATCH("/api/v1/departments/{id}")
    suspend fun updateDepartment(
        @Path("id") id: String,
        @Body body: UpdateDepartmentRequest,
    ): ApiEnvelope<DepartmentAdminItem>

    @DELETE("/api/v1/departments/{id}")
    suspend fun deleteDepartment(@Path("id") id: String): ApiEnvelope<DepartmentAdminItem>

    @GET("/api/v1/sessions")
    suspend fun listAdminSessions(
        @Query("departmentId") departmentId: String? = null,
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): ApiEnvelope<List<SessionAdminItem>>

    @POST("/api/v1/sessions")
    suspend fun createSession(@Body body: CreateSessionRequest): ApiEnvelope<SessionAdminItem>

    @PATCH("/api/v1/sessions/{id}")
    suspend fun updateSession(
        @Path("id") id: String,
        @Body body: UpdateSessionRequest,
    ): ApiEnvelope<SessionAdminItem>

    @PATCH("/api/v1/sessions/{id}")
    suspend fun updateSessionRaw(
        @Path("id") id: String,
        @Body body: kotlinx.serialization.json.JsonObject,
    ): ApiEnvelope<SessionAdminItem>

    @DELETE("/api/v1/sessions/{id}")
    suspend fun deleteSession(@Path("id") id: String): ApiEnvelope<SessionAdminItem>

    @GET("/api/v1/courses")
    suspend fun listAdminCourses(
        @Query("departmentId") departmentId: String? = null,
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("semester") semester: Int? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): ApiEnvelope<List<CourseAdminItem>>

    @POST("/api/v1/courses")
    suspend fun createCourse(@Body body: CreateCourseRequest): ApiEnvelope<CourseAdminItem>

    @PATCH("/api/v1/courses/{id}")
    suspend fun updateCourse(
        @Path("id") id: String,
        @Body body: UpdateCourseRequest,
    ): ApiEnvelope<CourseAdminItem>

    @PATCH("/api/v1/courses/{id}")
    suspend fun updateCourseRaw(
        @Path("id") id: String,
        @Body body: kotlinx.serialization.json.JsonObject,
    ): ApiEnvelope<CourseAdminItem>

    @DELETE("/api/v1/courses/{id}")
    suspend fun deleteCourse(@Path("id") id: String): ApiEnvelope<CourseAdminItem>

    @GET("/api/v1/semesters")
    suspend fun listSemesters(): ApiEnvelope<List<SemesterItem>>

    @PATCH("/api/v1/semesters/{id}")
    suspend fun renameSemester(@Path("id") id: String, @Body body: RenameSemesterRequest): ApiEnvelope<SemesterItem>

    @POST("/api/v1/catalog")
    suspend fun addCatalogCourse(@Body body: AddCatalogCourseRequest): ApiEnvelope<CatalogEntryCreated>

    @PATCH("/api/v1/catalog/{id}")
    suspend fun renameCatalogCourse(
        @Path("id") id: String,
        @Body body: RenameCatalogCourseRequest,
    ): ApiEnvelope<CatalogRenamedResponse>

    @DELETE("/api/v1/catalog/{id}")
    suspend fun deleteCatalogCourse(@Path("id") id: String): ApiEnvelope<IdOnlyResponse>

    @POST("/api/v1/users/roles/sub-admin")
    suspend fun appointSubAdmin(@Body body: AppointSubAdminRequest): ApiEnvelope<RoleAssignmentItem>

    @PATCH("/api/v1/admin/resources/{id}")
    suspend fun overrideResource(
        @Path("id") id: String,
        @Body body: AdminUpdateResourceRequest,
    ): ApiEnvelope<AdminOverrideResult>

    @HTTP(method = "DELETE", path = "/api/v1/admin/resources/{id}", hasBody = true)
    suspend fun forceDeleteResource(
        @Path("id") id: String,
        @Body body: AdminDeleteResourceRequest,
    ): ApiEnvelope<AdminOverrideResult>

    @GET("/api/v1/admin/audit-logs")
    suspend fun listAuditLogs(
        @Query("action") action: String? = null,
        @Query("actorId") actorId: String? = null,
        @Query("targetType") targetType: String? = null,
        @Query("targetId") targetId: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<AuditLogItem>>

    @DELETE("/api/v1/admin/resources/{id}")
    suspend fun adminForceDeleteResource(@Path("id") id: String): ApiEnvelope<SimpleMessageResponse>

    // Structured Library, Teacher Courses, Publish & Reports
    @GET("/api/v1/semesters/{id}")
    suspend fun getSemesterDetail(@Path("id") id: String): ApiEnvelope<SemesterDetailResponse>

    @GET("/api/v1/teacher/courses")
    suspend fun listTeacherCourses(): ApiEnvelope<List<SemesterCourseItem>>

    @GET("/api/v1/resources/platform")
    suspend fun listTeacherPlatformResources(
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<List<ResourceListItem>>

    @PATCH("/api/v1/users/me/student-profile")
    suspend fun updateStudentOtherColleges(@Body body: UpdateStudentProfileRequest): ApiEnvelope<MeResponse>

    @POST("/api/v1/resources/{id}/publish")
    suspend fun publishResource(
        @Path("id") id: String,
        @Body body: PublishResourceRequest,
    ): ApiEnvelope<ResourceDetail>

    @POST("/api/v1/catalog/{id}/categories")
    suspend fun createCategory(
        @Path("id") semesterCourseId: String,
        @Body body: CreateCategoryRequest,
    ): ApiEnvelope<CategoryItem>

    @PATCH("/api/v1/catalog/{id}/categories/{categoryId}")
    suspend fun updateCategory(
        @Path("id") semesterCourseId: String,
        @Path("categoryId") categoryId: String,
        @Body body: CreateCategoryRequest,
    ): ApiEnvelope<CategoryItem>

    @DELETE("/api/v1/catalog/{id}/categories/{categoryId}")
    suspend fun deleteCategory(
        @Path("id") semesterCourseId: String,
        @Path("categoryId") categoryId: String,
    ): ApiEnvelope<SimpleMessageResponse>

    @GET("/api/v1/catalog")
    suspend fun listCatalog(
        @Query("semesterId") semesterId: String,
        @Query("departmentId") departmentId: String,
    ): ApiEnvelope<List<SemesterCourseItem>>

    @POST("/api/v1/teacher/courses")
    suspend fun addTeacherCourse(
        @Body body: AddTeacherCourseRequest,
    ): ApiEnvelope<SemesterCourseItem>

    @DELETE("/api/v1/teacher/courses/{id}")
    suspend fun removeTeacherCourse(
        @Path("id") semesterCourseId: String,
    ): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/reports")
    suspend fun fileReport(@Body body: FileReportRequest): ApiEnvelope<SimpleMessageResponse>

    @POST("/api/v1/deletions/resources/{id}")
    suspend fun requestDeletion(
        @Path("id") id: String,
        @Body body: ReasonRequest,
    ): ApiEnvelope<SimpleMessageResponse>
}

@Serializable
data class InitUploadRequest(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isProtected: Boolean = false,
    val resourceId: String? = null,
)

@Serializable
data class InitUploadResponse(
    val mode: String,
    val uploadSessionId: String,
    val sessionUri: String? = null,
)

@Serializable
data class CompleteUploadRequest(
    val uploadSessionId: String,
    val driveFileId: String? = null,
    val changelog: String? = null,
    val title: String? = null,
    val resourceType: String? = null,
    val courseId: String? = null,
    val description: String? = null,
    val tags: List<String>? = null,
    val audience: String? = null,
    val isProtected: Boolean? = null,
    val folderId: String? = null,
    val semesterCourseId: String? = null,
    val categoryId: String? = null,
    val collegeId: String? = null,
    val sessionIds: List<String>? = null,
)

