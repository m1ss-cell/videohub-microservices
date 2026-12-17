package com.videohub.mediaworker.mapper;

import com.videohub.mediaworker.pojo.MediaVariant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MediaVariantMapper {

    @Insert("""
            INSERT INTO media_variant (job_id, video_id, source_version, attempt, quality, width, height, playlist_key, segment_count, status)
            VALUES (#{jobId}, #{videoId}, #{sourceVersion}, #{attempt}, #{quality}, #{width}, #{height}, #{playlistKey}, #{segmentCount}, #{status})
            ON CONFLICT (video_id, source_version, attempt, quality) DO UPDATE SET
                width = EXCLUDED.width,
                height = EXCLUDED.height,
                playlist_key = EXCLUDED.playlist_key,
                segment_count = EXCLUDED.segment_count,
                status = EXCLUDED.status
            """)
    int upsert(MediaVariant variant);

    @Select("SELECT * FROM media_variant WHERE job_id = #{jobId} AND attempt = #{attempt} ORDER BY quality ASC")
    List<MediaVariant> findByJobAndAttempt(@Param("jobId") String jobId, @Param("attempt") int attempt);
}
