package com.videohub.community.mapper;

import com.videohub.community.pojo.Message;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface MessageMapper {

    /**
     * Transaction-scoped advisory lock per (sender, receiver) pair so concurrent sends
     * atomically respect the 3-message non-mutual quota.
     */
    @Select("SELECT 1 FROM (SELECT pg_advisory_xact_lock(LEAST(#{senderId}, #{receiverId})::bigint * 2147483647 + GREATEST(#{senderId}, #{receiverId})::bigint)) AS lock_acquired")
    Integer acquireConversationLock(@Param("senderId") Integer senderId, @Param("receiverId") Integer receiverId);

    @Insert("""
            INSERT INTO message (sender_id, receiver_id, content, status, time)
            VALUES (#{senderId}, #{receiverId}, #{content}, #{status}, #{time})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "messageId", keyColumn = "message_id")
    int insert(Message message);

    @Update("UPDATE message SET status = 0 WHERE receiver_id = #{userId} AND status = 1")
    int markAllReadForUser(@Param("userId") Integer userId);

    @Update("UPDATE message SET status = 0 WHERE receiver_id = #{userId} AND sender_id = #{targetId} AND status = 1")
    int markConversationRead(@Param("userId") Integer userId, @Param("targetId") Integer targetId);

    @Select("""
            SELECT * FROM message
            WHERE sender_id = #{userId} OR receiver_id = #{userId}
            ORDER BY time DESC, message_id DESC
            """)
    List<Message> getByUserId(@Param("userId") Integer userId);

    @Select("""
            SELECT * FROM message
            WHERE (sender_id = #{userId} AND receiver_id = #{targetId})
               OR (sender_id = #{targetId} AND receiver_id = #{userId})
            ORDER BY time ASC, message_id ASC
            """)
    List<Message> getConversation(@Param("userId") Integer userId, @Param("targetId") Integer targetId);

    @Select("""
            SELECT * FROM message
            WHERE (sender_id = #{userId} AND receiver_id = #{targetId})
               OR (sender_id = #{targetId} AND receiver_id = #{userId})
            ORDER BY time DESC, message_id DESC
            LIMIT 1
            """)
    Message getLastMessage(@Param("userId") Integer userId, @Param("targetId") Integer targetId);

    @Select("SELECT COUNT(*) FROM message WHERE sender_id = #{senderId} AND receiver_id = #{receiverId}")
    int countSentMessages(@Param("senderId") Integer senderId, @Param("receiverId") Integer receiverId);

    @Select("SELECT COUNT(*) FROM message WHERE receiver_id = #{userId} AND sender_id = #{targetId} AND status = 1")
    int countUnreadFrom(@Param("userId") Integer userId, @Param("targetId") Integer targetId);

    @Select("""
            SELECT DISTINCT CASE WHEN sender_id = #{userId} THEN receiver_id ELSE sender_id END AS partner_id
            FROM message
            WHERE sender_id = #{userId} OR receiver_id = #{userId}
            """)
    List<Integer> getPartnerIds(@Param("userId") Integer userId);
}
