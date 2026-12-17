package com.videohub.community.mapper;

import com.videohub.community.pojo.CommunityContracts.OutboxEvent;
import com.videohub.community.pojo.CommunityContracts.UserSummary;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CommunitySupportMapper {

    @Insert("""
            INSERT INTO community_outbox_event (event_id, topic, event_type, aggregate_id, dedup_key, payload, status)
            VALUES (#{eventId}, #{topic}, #{eventType}, #{aggregateId}, #{dedupKey}, #{payload}, 'PENDING')
            """)
    int insertOutbox(OutboxEvent event);

    @Select("""
            SELECT * FROM community_outbox_event
            WHERE status = 'PENDING'
            ORDER BY created_at ASC
            LIMIT #{limit}
            """)
    List<OutboxEvent> findPendingOutbox(@Param("limit") int limit);

    @Update("""
            UPDATE community_outbox_event
            SET status = 'SENT',
                sent_at = CURRENT_TIMESTAMP,
                last_error = NULL
            WHERE event_id = #{eventId}
              AND status = 'PENDING'
            """)
    int markOutboxSent(@Param("eventId") String eventId);

    @Update("""
            UPDATE community_outbox_event
            SET retry_count = retry_count + 1,
                last_error = #{error},
                status = CASE WHEN retry_count + 1 >= 10 THEN 'FAILED' ELSE 'PENDING' END
            WHERE event_id = #{eventId}
            """)
    int recordOutboxFailure(@Param("eventId") String eventId, @Param("error") String error);

    @Insert("""
            INSERT INTO consumed_event_log (event_id, topic)
            VALUES (#{eventId}, #{topic})
            ON CONFLICT (event_id) DO NOTHING
            """)
    int tryMarkEventConsumed(@Param("eventId") String eventId, @Param("topic") String topic);

    @Insert("""
            INSERT INTO cooperation_message_dedup (dedup_key, request_id, event_version, receiver_id, message_id)
            VALUES (#{dedupKey}, #{requestId}, #{eventVersion}, #{receiverId}, #{messageId})
            ON CONFLICT (dedup_key) DO NOTHING
            """)
    int tryInsertCooperationMessageDedup(
            @Param("dedupKey") String dedupKey,
            @Param("requestId") Integer requestId,
            @Param("eventVersion") Integer eventVersion,
            @Param("receiverId") Integer receiverId,
            @Param("messageId") Integer messageId);

    @Select("""
            <script>
            SELECT user_id, username, nickname, avatar, role_id, status
            FROM user_profile_cache
            WHERE user_id IN
            <foreach collection="userIds" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<UserSummary> findCachedUsers(@Param("userIds") List<Integer> userIds);

    @Insert("""
            INSERT INTO user_profile_cache (user_id, username, nickname, avatar, role_id, status, updated_at)
            VALUES (#{userId}, #{username}, #{nickname}, #{avatar}, #{roleId}, #{status}, CURRENT_TIMESTAMP)
            ON CONFLICT (user_id) DO UPDATE SET
                username = EXCLUDED.username,
                nickname = EXCLUDED.nickname,
                avatar = EXCLUDED.avatar,
                role_id = EXCLUDED.role_id,
                status = EXCLUDED.status,
                updated_at = CURRENT_TIMESTAMP
            """)
    int upsertUserCache(UserSummary summary);
}
