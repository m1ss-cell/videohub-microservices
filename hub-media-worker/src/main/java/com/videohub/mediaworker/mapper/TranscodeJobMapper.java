package com.videohub.mediaworker.mapper;

import com.videohub.mediaworker.pojo.TranscodeJob;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface TranscodeJobMapper {

    @Insert("""
            INSERT INTO transcode_job (job_id, video_id, source_version, profile_version, source_key, status, attempt, max_attempts)
            VALUES (#{jobId}, #{videoId}, #{sourceVersion}, #{profileVersion}, #{sourceKey}, 'PENDING', 0, #{maxAttempts})
            ON CONFLICT (video_id, source_version, profile_version) DO NOTHING
            """)
    int insertIdempotent(TranscodeJob job);

    @Select("SELECT * FROM transcode_job WHERE job_id = #{jobId}")
    TranscodeJob findByJobId(@Param("jobId") String jobId);

    @Select("""
            SELECT * FROM transcode_job
            WHERE video_id = #{videoId}
              AND source_version = #{sourceVersion}
              AND profile_version = #{profileVersion}
            """)
    TranscodeJob findByUniqueKey(
            @Param("videoId") Integer videoId,
            @Param("sourceVersion") Integer sourceVersion,
            @Param("profileVersion") String profileVersion);

    /**
     * Atomically claims one PENDING job or one LEASED job whose lease has expired (using FOR UPDATE SKIP LOCKED).
     */
    @Select("""
            UPDATE transcode_job
            SET status = 'LEASED',
                attempt = attempt + 1,
                lease_owner = #{workerId},
                lease_expires_at = #{leaseExpiresAt},
                updated_at = CURRENT_TIMESTAMP
            WHERE job_id = (
                SELECT job_id FROM transcode_job
                WHERE (
                    status = 'PENDING'
                    OR (status = 'LEASED' AND lease_expires_at < CURRENT_TIMESTAMP)
                )
                  AND attempt < max_attempts
                ORDER BY created_at ASC
                FOR UPDATE SKIP LOCKED
                LIMIT 1
            )
            RETURNING *
            """)
    TranscodeJob claimNextLease(
            @Param("workerId") String workerId,
            @Param("leaseExpiresAt") LocalDateTime leaseExpiresAt);

    @Update("""
            UPDATE transcode_job
            SET lease_expires_at = #{newExpiresAt},
                updated_at = CURRENT_TIMESTAMP
            WHERE job_id = #{jobId}
              AND lease_owner = #{workerId}
              AND attempt = #{attempt}
              AND status = 'LEASED'
              AND lease_expires_at > CURRENT_TIMESTAMP
            """)
    int renewLease(
            @Param("jobId") String jobId,
            @Param("workerId") String workerId,
            @Param("attempt") int attempt,
            @Param("newExpiresAt") LocalDateTime newExpiresAt);

    /**
     * Only the current valid lease holder can transition the job to COMPLETED.
     */
    @Update("""
            UPDATE transcode_job
            SET status = 'COMPLETED',
                failure_stage = NULL,
                error_code = NULL,
                error_message = NULL,
                updated_at = CURRENT_TIMESTAMP
            WHERE job_id = #{jobId}
              AND lease_owner = #{workerId}
              AND attempt = #{attempt}
              AND status = 'LEASED'
              AND lease_expires_at > CURRENT_TIMESTAMP
            """)
    int completeIfLeaseValid(
            @Param("jobId") String jobId,
            @Param("workerId") String workerId,
            @Param("attempt") int attempt);

    /**
     * Releases a failed attempt back to PENDING for retry, or transitions to terminal FAILED when attempts are exhausted.
     */
    @Update("""
            UPDATE transcode_job
            SET status = CASE WHEN attempt >= max_attempts THEN 'FAILED' ELSE 'PENDING' END,
                lease_owner = NULL,
                lease_expires_at = NULL,
                failure_stage = #{failureStage},
                error_code = #{errorCode},
                error_message = #{errorMessage},
                updated_at = CURRENT_TIMESTAMP
            WHERE job_id = #{jobId}
              AND lease_owner = #{workerId}
              AND attempt = #{attempt}
              AND status = 'LEASED'
            """)
    int failAttemptIfLeaseValid(
            @Param("jobId") String jobId,
            @Param("workerId") String workerId,
            @Param("attempt") int attempt,
            @Param("failureStage") String failureStage,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage);

    @Select("SELECT COUNT(*) FROM transcode_job WHERE video_id = #{videoId} AND source_version > #{oldVersion}")
    int countNewerJobsForVideo(@Param("videoId") Integer videoId, @Param("oldVersion") Integer oldVersion);

    @Select("SELECT COUNT(*) FROM transcode_job WHERE source_key = #{objectPrefix} AND status IN ('PENDING', 'LEASED')")
    int countActiveJobsReferencingKey(@Param("objectPrefix") String objectPrefix);
}
