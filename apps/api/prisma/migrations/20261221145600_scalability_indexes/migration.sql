-- Add additive scalability indexes for AuditLog, StudentProfile, and Resource.
-- NOTE: For large live production tables (50+ colleges), run these statements
-- manually with CREATE INDEX CONCURRENTLY outside a transaction first, then mark
-- this migration applied via `prisma migrate resolve --applied`.

-- CreateIndex
CREATE INDEX "audit_log_created_at_idx" ON "audit_logs"("createdAt" DESC);

-- CreateIndex
CREATE INDEX "audit_log_action_created_at_idx" ON "audit_logs"("action", "createdAt" DESC);

-- CreateIndex
CREATE INDEX "audit_log_target_idx" ON "audit_logs"("targetType", "targetId");

-- CreateIndex
CREATE INDEX "idx_student_college_verification_status" ON "student_profiles"("collegeId", "verificationStatus");

-- CreateIndex
CREATE INDEX "idx_student_scope_verification_status" ON "student_profiles"("collegeId", "departmentId", "sessionId", "verificationStatus");

-- CreateIndex
CREATE INDEX "idx_resource_audience_state_created_at" ON "resources"("audience", "state", "createdAt" DESC);
