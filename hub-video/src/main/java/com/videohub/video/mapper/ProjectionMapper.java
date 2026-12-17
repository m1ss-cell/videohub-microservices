package com.videohub.video.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface ProjectionMapper {

    @Insert("""
            INSERT INTO consumed_event_log (event_id, topic)
            VALUES (#{eventId}, #{topic})
            ON CONFLICT (event_id) DO NOTHING
            """)
    int tryMarkEventConsumed(@Param("eventId") String eventId, @Param("topic") String topic);

    @Insert("""
            INSERT INTO author_profile_cache (user_id, username, nickname, avatar, updated_at)
            VALUES (#{userId}, #{username}, #{nickname}, #{avatar}, CURRENT_TIMESTAMP)
            ON CONFLICT (user_id) DO UPDATE SET
                username = EXCLUDED.username,
                nickname = EXCLUDED.nickname,
                avatar = EXCLUDED.avatar,
                updated_at = CURRENT_TIMESTAMP
            """)
    int upsertAuthorProfile(
            @Param("userId") Integer userId,
            @Param("username") String username,
            @Param("nickname") String nickname,
            @Param("avatar") String avatar);

    @Insert("""
            INSERT INTO video_view_summary (video_id, total_views, updated_at)
            VALUES (#{videoId}, #{totalViews}, CURRENT_TIMESTAMP)
            ON CONFLICT (video_id) DO UPDATE SET
                total_views = EXCLUDED.total_views,
                updated_at = CURRENT_TIMESTAMP
            """)
    int upsertViewSummary(@Param("videoId") Integer videoId, @Param("totalViews") Long totalViews);

    @Insert("""
            INSERT INTO user_follow_projection (follower_id, following_id, event_version, updated_at)
            VALUES (#{followerId}, #{followingId}, #{eventVersion}, CURRENT_TIMESTAMP)
            ON CONFLICT (follower_id, following_id) DO UPDATE SET
                event_version = EXCLUDED.event_version,
                updated_at = CURRENT_TIMESTAMP
            WHERE user_follow_projection.event_version <= EXCLUDED.event_version
            """)
    int upsertFollow(
            @Param("followerId") Integer followerId,
            @Param("followingId") Integer followingId,
            @Param("eventVersion") long eventVersion);

    @Delete("""
            DELETE FROM user_follow_projection
            WHERE follower_id = #{followerId}
              AND following_id = #{followingId}
              AND event_version <= #{eventVersion}
            """)
    int deleteFollowIfNotStale(
            @Param("followerId") Integer followerId,
            @Param("followingId") Integer followingId,
            @Param("eventVersion") long eventVersion);

    @Insert("""
            INSERT INTO user_favorite_projection (user_id, video_id, favorited_at, event_version)
            VALUES (#{userId}, #{videoId}, COALESCE(#{favoritedAt}, CURRENT_TIMESTAMP), #{eventVersion})
            ON CONFLICT (user_id, video_id) DO UPDATE SET
                favorited_at = EXCLUDED.favorited_at,
                event_version = EXCLUDED.event_version
            WHERE user_favorite_projection.event_version <= EXCLUDED.event_version
            """)
    int upsertFavorite(
            @Param("userId") Integer userId,
            @Param("videoId") Integer videoId,
            @Param("favoritedAt") LocalDateTime favoritedAt,
            @Param("eventVersion") long eventVersion);

    @Delete("""
            DELETE FROM user_favorite_projection
            WHERE user_id = #{userId}
              AND video_id = #{videoId}
              AND event_version <= #{eventVersion}
            """)
    int deleteFavoriteIfNotStale(
            @Param("userId") Integer userId,
            @Param("videoId") Integer videoId,
            @Param("eventVersion") long eventVersion);

    @Select("SELECT COUNT(*) FROM author_profile_cache WHERE user_id = #{userId}")
    int hasAuthorProfile(@Param("userId") Integer userId);
}
