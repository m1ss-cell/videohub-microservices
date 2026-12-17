package com.videohub.mediaworker.mapper;

import com.videohub.mediaworker.pojo.MediaCleanupTask;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface MediaCleanupMapper {

    @Insert("""
            INSERT INTO media_cleanup_task (cleanup_id, event_id, video_id, old_version, object_prefix, status, eligible_after)
            VALUES (#{cleanupId}, #{eventId}, #{videoId}, #{oldVersion}, #{objectPrefix}, 'PENDING', #{eligibleAfter})
            ON CONFLICT (event_id) DO NOTHING
            """)
    int insertIdempotent(MediaCleanupTask task);

    @Select("""
            SELECT * FROM media_cleanup_task
            WHERE status = 'PENDING'
              AND eligible_after <= CURRENT_TIMESTAMP
            ORDER BY created_at ASC
            LIMIT #{limit}
            """)
    List<MediaCleanupTask> findEligible(@Param("limit") int limit);

    @Update("""
            UPDATE media_cleanup_task
            SET status = #{status},
                processed_at = CURRENT_TIMESTAMP
            WHERE cleanup_id = #{cleanupId}
            """)
    int updateStatus(@Param("cleanupId") String cleanupId, @Param("status") String status);
}
