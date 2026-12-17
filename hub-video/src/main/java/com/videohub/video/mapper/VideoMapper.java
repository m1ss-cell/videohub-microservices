package com.videohub.video.mapper;

import com.videohub.video.pojo.Video;
import com.videohub.video.pojo.VideoCardDto;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface VideoMapper {

    @Insert("""
            INSERT INTO video (
                title, description, upload_time, file_path, uploader_id, cover_img,
                category, tags, status, hls_status, source_version, active_hls_version, source_asset_id, deleted
            )
            VALUES (
                #{title}, #{description}, #{uploadTime}, #{filePath}, #{uploaderId}, #{coverImg},
                COALESCE(NULLIF(#{category}, ''), '综合'), COALESCE(#{tags}, ''),
                COALESCE(#{status}, 0), COALESCE(#{hlsStatus}, 'NONE'),
                COALESCE(#{sourceVersion}, 1), COALESCE(#{activeHlsVersion}, 0), #{sourceAssetId}, false
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "videoId", keyColumn = "video_id")
    void insertVideo(Video video);

    @Update("""
            UPDATE video
            SET title = #{title},
                description = #{description},
                cover_img = #{coverImg},
                file_path = #{filePath},
                category = COALESCE(NULLIF(#{category}, ''), '综合'),
                tags = COALESCE(#{tags}, ''),
                status = COALESCE(#{status}, 0),
                source_version = #{sourceVersion},
                source_asset_id = #{sourceAssetId}
            WHERE video_id = #{videoId}
              AND deleted = false
            """)
    int updateVideo(Video video);

    @Update("""
            UPDATE video
            SET status = #{status}
            WHERE video_id = #{videoId}
              AND deleted = false
            """)
    int updateVideoStatus(@Param("videoId") Integer videoId, @Param("status") Integer status);

    @Update("""
            UPDATE video
            SET deleted = true,
                status = 1,
                deleted_at = CURRENT_TIMESTAMP
            WHERE video_id = #{videoId}
              AND deleted = false
            """)
    int softDeleteVideo(@Param("videoId") Integer videoId);

    @Update("""
            UPDATE video
            SET hls_status = 'PROCESSING'
            WHERE video_id = #{videoId}
              AND deleted = false
              AND source_version = #{sourceVersion}
              AND hls_status != 'READY'
            """)
    int markTranscodeProcessing(
            @Param("videoId") Integer videoId,
            @Param("sourceVersion") Integer sourceVersion);

    @Update("""
            UPDATE video
            SET hls_status = 'READY',
                active_hls_version = #{sourceVersion},
                hls_480p_path = #{hls480pPath},
                hls_1080p_path = #{hls1080pPath},
                hls_master_path = #{hlsMasterPath}
            WHERE video_id = #{videoId}
              AND deleted = false
              AND source_version = #{sourceVersion}
            """)
    int publishTranscodeReady(
            @Param("videoId") Integer videoId,
            @Param("sourceVersion") Integer sourceVersion,
            @Param("hls480pPath") String hls480pPath,
            @Param("hls1080pPath") String hls1080pPath,
            @Param("hlsMasterPath") String hlsMasterPath);

    @Update("""
            UPDATE video
            SET hls_status = 'FAILED'
            WHERE video_id = #{videoId}
              AND deleted = false
              AND source_version = #{sourceVersion}
              AND active_hls_version < #{sourceVersion}
            """)
    int markTranscodeFailed(
            @Param("videoId") Integer videoId,
            @Param("sourceVersion") Integer sourceVersion);

    @Select("SELECT COUNT(*) FROM video WHERE deleted = false AND (file_path = #{mediaPath} OR cover_img = #{mediaPath}) AND video_id != #{excludeVideoId}")
    int countOtherVideoMediaRefs(@Param("mediaPath") String mediaPath, @Param("excludeVideoId") Integer excludeVideoId);

    @Select("SELECT * FROM video WHERE video_id = #{videoId}")
    Video getVideoByIdIncludingDeleted(@Param("videoId") Integer videoId);

    @Select("SELECT * FROM video WHERE video_id = #{videoId} AND deleted = false")
    Video getVideoById(@Param("videoId") Integer videoId);

    @Select("SELECT * FROM video WHERE uploader_id = #{userId} AND deleted = false ORDER BY upload_time DESC, video_id DESC")
    List<Video> getByUserIdAll(@Param("userId") Integer userId);

    @Select("SELECT * FROM video WHERE uploader_id = #{userId} AND deleted = false AND COALESCE(status, 0) = 0 ORDER BY upload_time DESC, video_id DESC")
    List<Video> getByUserIdPublic(@Param("userId") Integer userId);

    @Select("""
            <script>
            SELECT * FROM video
            WHERE deleted = false
              AND COALESCE(status, 0) = 0
            <if test="excludeIds != null and excludeIds.size() > 0">
                AND video_id NOT IN
                <foreach collection="excludeIds" item="id" open="(" separator="," close=")">
                    #{id}
                </foreach>
            </if>
            ORDER BY random()
            LIMIT #{limit}
            </script>
            """)
    List<Video> getRandomVideosExcluding(@Param("excludeIds") List<Integer> excludeIds, @Param("limit") Integer limit);

    @Select("""
            <script>
            SELECT * FROM video
            WHERE deleted = false
              AND COALESCE(status, 0) = 0
              AND video_id IN
            <foreach collection="includeIds" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            ORDER BY random()
            LIMIT #{limit}
            </script>
            """)
    List<Video> getRandomVideosByIds(@Param("includeIds") List<Integer> includeIds, @Param("limit") Integer limit);

    @Select("""
            <script>
            SELECT
                v.video_id,
                v.title,
                v.description,
                v.upload_time,
                v.file_path,
                v.cover_img,
                v.category,
                v.tags,
                v.status,
                v.hls_status,
                v.uploader_id,
                COALESCE(u.nickname, u.username, '匿名创作者') AS uploader_nickname,
                u.username AS uploader_username,
                u.avatar AS uploader_avatar,
                COALESCE(vs.total_views, 0) AS view_count
            FROM video v
            LEFT JOIN author_profile_cache u ON u.user_id = v.uploader_id
            LEFT JOIN video_view_summary vs ON vs.video_id = v.video_id
            WHERE v.deleted = false
              AND COALESCE(v.status, 0) = 0
                <if test="keyword != null and keyword != ''">
                    AND (
                        v.title ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(v.description, '') ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(v.tags, '') ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(v.category, '') ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(u.nickname, '') ILIKE '%' || #{keyword} || '%'
                    )
                </if>
                <if test="category != null and category != '' and category != '全部'">
                    AND v.category = #{category}
                </if>
            <choose>
                <when test="sort == 'popular'">
                    ORDER BY view_count DESC, v.upload_time DESC NULLS LAST, v.video_id DESC
                </when>
                <when test="sort == 'random'">
                    ORDER BY random()
                </when>
                <otherwise>
                    ORDER BY v.upload_time DESC NULLS LAST, v.video_id DESC
                </otherwise>
            </choose>
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<VideoCardDto> searchFeedVideos(
            @Param("keyword") String keyword,
            @Param("category") String category,
            @Param("sort") String sort,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM video v
            LEFT JOIN author_profile_cache u ON u.user_id = v.uploader_id
            WHERE v.deleted = false
              AND COALESCE(v.status, 0) = 0
                <if test="keyword != null and keyword != ''">
                    AND (
                        v.title ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(v.description, '') ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(v.tags, '') ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(v.category, '') ILIKE '%' || #{keyword} || '%'
                        OR COALESCE(u.nickname, '') ILIKE '%' || #{keyword} || '%'
                    )
                </if>
                <if test="category != null and category != '' and category != '全部'">
                    AND v.category = #{category}
                </if>
            </script>
            """)
    long countFeedVideos(@Param("keyword") String keyword, @Param("category") String category);

    @Select("""
            SELECT category
            FROM video
            WHERE deleted = false
              AND COALESCE(status, 0) = 0
              AND category IS NOT NULL AND category != ''
            GROUP BY category
            ORDER BY COUNT(*) DESC, category ASC
            """)
    List<String> listDistinctCategories();

    @Select("""
            SELECT
                v.video_id,
                v.title,
                v.description,
                v.upload_time,
                v.file_path,
                v.cover_img,
                v.category,
                v.tags,
                v.status,
                v.hls_status,
                v.uploader_id,
                COALESCE(u.nickname, u.username, '匿名创作者') AS uploader_nickname,
                u.username AS uploader_username,
                u.avatar AS uploader_avatar,
                COALESCE(vs.total_views, 0) AS view_count
            FROM video v
            LEFT JOIN author_profile_cache u ON u.user_id = v.uploader_id
            LEFT JOIN video_view_summary vs ON vs.video_id = v.video_id
            WHERE v.video_id != #{excludeVideoId}
              AND v.deleted = false
              AND COALESCE(v.status, 0) = 0
            ORDER BY v.upload_time DESC NULLS LAST, v.video_id DESC
            LIMIT 100
            """)
    List<VideoCardDto> findRelatedCandidates(@Param("excludeVideoId") Integer excludeVideoId);

    @Select("""
            SELECT
                v.video_id,
                v.title,
                v.description,
                v.upload_time,
                v.file_path,
                v.cover_img,
                v.category,
                v.tags,
                v.status,
                v.hls_status,
                v.uploader_id,
                COALESCE(u.nickname, u.username, '匿名创作者') AS uploader_nickname,
                u.username AS uploader_username,
                u.avatar AS uploader_avatar,
                COALESCE(vs.total_views, 0) AS view_count
            FROM video v
            INNER JOIN user_follow_projection f ON f.following_id = v.uploader_id AND f.follower_id = #{userId}
            LEFT JOIN author_profile_cache u ON u.user_id = v.uploader_id
            LEFT JOIN video_view_summary vs ON vs.video_id = v.video_id
            WHERE v.deleted = false
              AND COALESCE(v.status, 0) = 0
            ORDER BY v.upload_time DESC NULLS LAST, v.video_id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<VideoCardDto> getFollowingFeed(
            @Param("userId") Integer userId,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            SELECT COUNT(*)
            FROM video v
            INNER JOIN user_follow_projection f ON f.following_id = v.uploader_id AND f.follower_id = #{userId}
            WHERE v.deleted = false
              AND COALESCE(v.status, 0) = 0
            """)
    long countFollowingFeed(@Param("userId") Integer userId);

    @Select("""
            SELECT
                v.video_id,
                v.title,
                v.description,
                v.upload_time,
                v.file_path,
                v.cover_img,
                v.category,
                v.tags,
                v.status,
                v.hls_status,
                v.uploader_id,
                COALESCE(u.nickname, u.username, '匿名创作者') AS uploader_nickname,
                u.username AS uploader_username,
                u.avatar AS uploader_avatar,
                COALESCE(vs.total_views, 0) AS view_count,
                fav.favorited_at AS favorited_at
            FROM user_favorite_projection fav
            INNER JOIN video v ON v.video_id = fav.video_id
            LEFT JOIN author_profile_cache u ON u.user_id = v.uploader_id
            LEFT JOIN video_view_summary vs ON vs.video_id = v.video_id
            WHERE fav.user_id = #{userId}
              AND v.deleted = false
              AND COALESCE(v.status, 0) = 0
            ORDER BY fav.favorited_at DESC, v.video_id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<VideoCardDto> getFavoriteVideos(
            @Param("userId") Integer userId,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            SELECT COUNT(*)
            FROM user_favorite_projection fav
            INNER JOIN video v ON v.video_id = fav.video_id
            WHERE fav.user_id = #{userId}
              AND v.deleted = false
              AND COALESCE(v.status, 0) = 0
            """)
    long countFavoriteVideos(@Param("userId") Integer userId);

    @Select("""
            <script>
            SELECT
                v.video_id,
                v.title,
                v.description,
                v.upload_time,
                v.file_path,
                v.cover_img,
                v.category,
                v.tags,
                v.status,
                v.hls_status,
                v.uploader_id,
                COALESCE(u.nickname, u.username, '匿名创作者') AS uploader_nickname,
                u.username AS uploader_username,
                u.avatar AS uploader_avatar,
                COALESCE(vs.total_views, 0) AS view_count
            FROM video v
            LEFT JOIN author_profile_cache u ON u.user_id = v.uploader_id
            LEFT JOIN video_view_summary vs ON vs.video_id = v.video_id
            WHERE v.deleted = false
              AND COALESCE(v.status, 0) = 0
                <if test="category != null and category != '' and category != '全部'">
                    AND v.category = #{category}
                </if>
                <if test="excludeIds != null and excludeIds.size() > 0">
                    AND v.video_id NOT IN
                    <foreach collection="excludeIds" item="id" open="(" separator="," close=")">
                        #{id}
                    </foreach>
                </if>
            ORDER BY random()
            LIMIT #{limit}
            </script>
            """)
    List<VideoCardDto> getRecommendedCards(
            @Param("category") String category,
            @Param("excludeIds") List<Integer> excludeIds,
            @Param("limit") int limit);
}
