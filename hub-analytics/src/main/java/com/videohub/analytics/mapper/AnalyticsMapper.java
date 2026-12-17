package com.videohub.analytics.mapper;

import com.videohub.analytics.pojo.AnalyticsModels.CurrentVideoStats;
import com.videohub.analytics.pojo.AnalyticsModels.DailyStatPoint;
import com.videohub.analytics.pojo.AnalyticsModels.RetentionBucketStat;
import com.videohub.analytics.pojo.AnalyticsModels.TrafficSourceStat;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface AnalyticsMapper {

    @Insert("""
            INSERT INTO analytics_consumed_event (consumer_group, event_id, topic)
            VALUES (#{consumerGroup}, #{eventId}, #{topic})
            ON CONFLICT (consumer_group, event_id) DO NOTHING
            """)
    int tryClaimEvent(
            @Param("consumerGroup") String consumerGroup,
            @Param("eventId") String eventId,
            @Param("topic") String topic);

    @Insert("""
            INSERT INTO play_session_dedup (play_session_id, event_type, video_id)
            VALUES (#{playSessionId}, #{eventType}, #{videoId})
            ON CONFLICT (play_session_id, event_type) DO NOTHING
            """)
    int tryClaimPlaySessionEvent(
            @Param("playSessionId") String playSessionId,
            @Param("eventType") String eventType,
            @Param("videoId") Integer videoId);

    @Insert("""
            INSERT INTO views (video_id, month, count)
            VALUES (#{videoId}, #{month}, 1)
            ON CONFLICT (video_id, month) DO UPDATE SET count = views.count + 1
            """)
    int incrementMonthlyView(@Param("videoId") Integer videoId, @Param("month") LocalDate month);

    @Select("SELECT COALESCE(count, 0) FROM views WHERE video_id = #{videoId} AND month = #{month}")
    Integer getMonthlyViewCount(@Param("videoId") Integer videoId, @Param("month") LocalDate month);

    @Insert("""
            INSERT INTO video_viewer_daily (video_id, stat_date, visitor_key)
            VALUES (#{videoId}, #{statDate}, #{visitorKey})
            ON CONFLICT (video_id, stat_date, visitor_key) DO NOTHING
            """)
    int insertDailyViewer(
            @Param("videoId") Integer videoId,
            @Param("statDate") LocalDate statDate,
            @Param("visitorKey") String visitorKey);

    @Insert("""
            INSERT INTO video_daily_stats (video_id, stat_date, view_count, unique_viewers)
            VALUES (#{videoId}, #{statDate}, 1, #{uniqueInc})
            ON CONFLICT (video_id, stat_date) DO UPDATE SET
                view_count = video_daily_stats.view_count + 1,
                unique_viewers = video_daily_stats.unique_viewers + #{uniqueInc}
            """)
    int incrementDailyView(
            @Param("videoId") Integer videoId,
            @Param("statDate") LocalDate statDate,
            @Param("uniqueInc") int uniqueInc);

    @Insert("""
            INSERT INTO video_traffic_source (video_id, source_name, view_count)
            VALUES (#{videoId}, #{sourceName}, 1)
            ON CONFLICT (video_id, source_name) DO UPDATE SET
                view_count = video_traffic_source.view_count + 1
            """)
    int incrementTrafficSource(@Param("videoId") Integer videoId, @Param("sourceName") String sourceName);

    @Insert("""
            INSERT INTO video_daily_stats (video_id, stat_date, watch_duration_sec, completion_count)
            VALUES (#{videoId}, #{statDate}, #{watchSeconds}, #{completionInc})
            ON CONFLICT (video_id, stat_date) DO UPDATE SET
                watch_duration_sec = video_daily_stats.watch_duration_sec + #{watchSeconds},
                completion_count = video_daily_stats.completion_count + #{completionInc}
            """)
    int recordDailyWatchProgress(
            @Param("videoId") Integer videoId,
            @Param("statDate") LocalDate statDate,
            @Param("watchSeconds") int watchSeconds,
            @Param("completionInc") int completionInc);

    @Insert("""
            INSERT INTO video_retention_bucket (video_id, bucket_index, reach_count)
            VALUES (#{videoId}, #{bucketIndex}, 1)
            ON CONFLICT (video_id, bucket_index) DO UPDATE SET
                reach_count = video_retention_bucket.reach_count + 1
            """)
    int incrementRetentionBucket(@Param("videoId") Integer videoId, @Param("bucketIndex") int bucketIndex);

    @Insert("""
            INSERT INTO video_daily_stats (video_id, stat_date, comment_count)
            VALUES (#{videoId}, #{statDate}, 1)
            ON CONFLICT (video_id, stat_date) DO UPDATE SET comment_count = video_daily_stats.comment_count + 1
            """)
    int incrementDailyComment(@Param("videoId") Integer videoId, @Param("statDate") LocalDate statDate);

    @Insert("""
            INSERT INTO video_daily_stats (video_id, stat_date, danmaku_count)
            VALUES (#{videoId}, #{statDate}, 1)
            ON CONFLICT (video_id, stat_date) DO UPDATE SET danmaku_count = video_daily_stats.danmaku_count + 1
            """)
    int incrementDailyDanmaku(@Param("videoId") Integer videoId, @Param("statDate") LocalDate statDate);

    @Insert("""
            INSERT INTO video_daily_stats (video_id, stat_date, like_count, favorite_count, share_count)
            VALUES (#{videoId}, #{statDate}, GREATEST(0, #{likeDelta}), GREATEST(0, #{favDelta}), GREATEST(0, #{shareDelta}))
            ON CONFLICT (video_id, stat_date) DO UPDATE SET
                like_count = GREATEST(0, video_daily_stats.like_count + #{likeDelta}),
                favorite_count = GREATEST(0, video_daily_stats.favorite_count + #{favDelta}),
                share_count = GREATEST(0, video_daily_stats.share_count + #{shareDelta})
            """)
    int adjustDailyInteraction(
            @Param("videoId") Integer videoId,
            @Param("statDate") LocalDate statDate,
            @Param("likeDelta") int likeDelta,
            @Param("favDelta") int favDelta,
            @Param("shareDelta") int shareDelta);

    @Insert("""
            INSERT INTO video_daily_stats (video_id, stat_date, new_followers)
            VALUES (#{videoId}, #{statDate}, 1)
            ON CONFLICT (video_id, stat_date) DO UPDATE SET new_followers = video_daily_stats.new_followers + 1
            """)
    int incrementDailyFollower(@Param("videoId") Integer videoId, @Param("statDate") LocalDate statDate);

    @Insert("""
            INSERT INTO video_current_stats (video_id, total_views, current_likes, current_favorites, current_comments, current_danmaku, updated_at)
            VALUES (#{videoId}, GREATEST(0, #{viewDelta}), GREATEST(0, #{likeDelta}), GREATEST(0, #{favDelta}), GREATEST(0, #{commentDelta}), GREATEST(0, #{danmakuDelta}), CURRENT_TIMESTAMP)
            ON CONFLICT (video_id) DO UPDATE SET
                total_views = GREATEST(0, video_current_stats.total_views + #{viewDelta}),
                current_likes = GREATEST(0, video_current_stats.current_likes + #{likeDelta}),
                current_favorites = GREATEST(0, video_current_stats.current_favorites + #{favDelta}),
                current_comments = GREATEST(0, video_current_stats.current_comments + #{commentDelta}),
                current_danmaku = GREATEST(0, video_current_stats.current_danmaku + #{danmakuDelta}),
                updated_at = CURRENT_TIMESTAMP
            """)
    int adjustCurrentStats(
            @Param("videoId") Integer videoId,
            @Param("viewDelta") long viewDelta,
            @Param("likeDelta") long likeDelta,
            @Param("favDelta") long favDelta,
            @Param("commentDelta") long commentDelta,
            @Param("danmakuDelta") long danmakuDelta);

    @Select("SELECT * FROM video_current_stats WHERE video_id = #{videoId}")
    CurrentVideoStats getCurrentStats(@Param("videoId") Integer videoId);

    @Select("""
            SELECT stat_date,
                   COALESCE(SUM(view_count), 0) AS view_count,
                   COALESCE(SUM(unique_viewers), 0) AS unique_viewers,
                   COALESCE(SUM(like_count), 0) AS like_count,
                   COALESCE(SUM(favorite_count), 0) AS favorite_count,
                   COALESCE(SUM(share_count), 0) AS share_count,
                   COALESCE(SUM(comment_count), 0) AS comment_count,
                   COALESCE(SUM(danmaku_count), 0) AS danmaku_count,
                   COALESCE(SUM(completion_count), 0) AS completion_count,
                   COALESCE(SUM(watch_duration_sec), 0) AS watch_duration_sec,
                   COALESCE(SUM(new_followers), 0) AS new_followers
            FROM video_daily_stats
            WHERE video_id = #{videoId}
              AND stat_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY stat_date
            ORDER BY stat_date ASC
            """)
    List<DailyStatPoint> getVideoDailyTrend(
            @Param("videoId") Integer videoId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            SELECT s.stat_date,
                   COALESCE(SUM(s.view_count), 0) AS view_count,
                   COALESCE(SUM(s.unique_viewers), 0) AS unique_viewers,
                   COALESCE(SUM(s.like_count), 0) AS like_count,
                   COALESCE(SUM(s.favorite_count), 0) AS favorite_count,
                   COALESCE(SUM(s.share_count), 0) AS share_count,
                   COALESCE(SUM(s.comment_count), 0) AS comment_count,
                   COALESCE(SUM(s.danmaku_count), 0) AS danmaku_count,
                   COALESCE(SUM(s.completion_count), 0) AS completion_count,
                   COALESCE(SUM(s.watch_duration_sec), 0) AS watch_duration_sec,
                   COALESCE(SUM(s.new_followers), 0) AS new_followers
            FROM video_daily_stats s
            INNER JOIN video_meta_projection m ON m.video_id = s.video_id AND m.deleted = false
            WHERE m.uploader_id = #{uploaderId}
              AND s.stat_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY s.stat_date
            ORDER BY s.stat_date ASC
            """)
    List<DailyStatPoint> getCreatorDailyTrend(
            @Param("uploaderId") Integer uploaderId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("SELECT source_name, view_count FROM video_traffic_source WHERE video_id = #{videoId} ORDER BY view_count DESC")
    List<TrafficSourceStat> getVideoTrafficSources(@Param("videoId") Integer videoId);

    @Select("""
            SELECT t.source_name, COALESCE(SUM(t.view_count), 0) AS view_count
            FROM video_traffic_source t
            INNER JOIN video_meta_projection m ON m.video_id = t.video_id AND m.deleted = false
            WHERE m.uploader_id = #{uploaderId}
            GROUP BY t.source_name
            ORDER BY view_count DESC
            """)
    List<TrafficSourceStat> getCreatorTrafficSources(@Param("uploaderId") Integer uploaderId);

    @Select("SELECT bucket_index, reach_count FROM video_retention_bucket WHERE video_id = #{videoId} ORDER BY bucket_index ASC")
    List<RetentionBucketStat> getRetentionBuckets(@Param("videoId") Integer videoId);

    @Select("SELECT COUNT(*) FROM video_meta_projection WHERE uploader_id = #{uploaderId} AND deleted = false")
    int countCreatorVideos(@Param("uploaderId") Integer uploaderId);

    @Insert("""
            INSERT INTO video_meta_projection (video_id, uploader_id, title, deleted, updated_at)
            VALUES (#{videoId}, #{uploaderId}, #{title}, false, CURRENT_TIMESTAMP)
            ON CONFLICT (video_id) DO UPDATE SET
                uploader_id = EXCLUDED.uploader_id,
                updated_at = CURRENT_TIMESTAMP
            """)
    int upsertVideoMeta(@Param("videoId") Integer videoId, @Param("uploaderId") Integer uploaderId, @Param("title") String title);

    @Update("UPDATE video_meta_projection SET deleted = true, updated_at = CURRENT_TIMESTAMP WHERE video_id = #{videoId}")
    int markVideoDeleted(@Param("videoId") Integer videoId);
}
