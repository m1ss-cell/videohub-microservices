package com.videohub.video.mapper;

import com.videohub.video.pojo.VideoContracts.OutboxEvent;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface OutboxEventMapper {

    @Insert("""
            INSERT INTO video_outbox_event (event_id, topic, event_type, aggregate_id, dedup_key, payload, status)
            VALUES (#{eventId}, #{topic}, #{eventType}, #{aggregateId}, #{dedupKey}, #{payload}, 'PENDING')
            """)
    int insert(OutboxEvent event);

    @Select("""
            SELECT * FROM video_outbox_event
            WHERE status = 'PENDING'
            ORDER BY created_at ASC
            LIMIT #{limit}
            """)
    List<OutboxEvent> findPending(@Param("limit") int limit);

    @Update("""
            UPDATE video_outbox_event
            SET status = 'SENT',
                sent_at = CURRENT_TIMESTAMP,
                last_error = NULL
            WHERE event_id = #{eventId}
              AND status = 'PENDING'
            """)
    int markSent(@Param("eventId") String eventId);

    @Update("""
            UPDATE video_outbox_event
            SET retry_count = retry_count + 1,
                last_error = #{error},
                status = CASE WHEN retry_count + 1 >= 10 THEN 'FAILED' ELSE 'PENDING' END
            WHERE event_id = #{eventId}
            """)
    int recordFailure(@Param("eventId") String eventId, @Param("error") String error);
}
