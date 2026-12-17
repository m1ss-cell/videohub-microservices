package com.videohub.community.mapper;

import com.videohub.community.pojo.Comment;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CommentMapper {

    @Insert("""
            INSERT INTO comment (video_id, user_id, content, create_time, parent_comment_id, status)
            VALUES (#{videoId}, #{userId}, #{content}, #{createTime}, #{parentCommentId}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "commentId", keyColumn = "comment_id")
    int insert(Comment comment);

    @Select("SELECT * FROM comment WHERE comment_id = #{commentId}")
    Comment getById(@Param("commentId") Integer commentId);

    @Select("""
            SELECT * FROM comment
            WHERE video_id = #{videoId}
              AND status = 0
              AND parent_comment_id IS NULL
            ORDER BY is_pinned DESC, pinned_time DESC NULLS LAST, create_time DESC, comment_id DESC
            """)
    List<Comment> getApprovedTopLevel(@Param("videoId") Integer videoId);

    @Select("""
            SELECT * FROM comment
            WHERE parent_comment_id = #{commentId}
              AND status = 0
            ORDER BY create_time ASC, comment_id ASC
            """)
    List<Comment> getApprovedChildren(@Param("commentId") Integer commentId);

    @Select("""
            SELECT * FROM comment
            WHERE status = 1
            ORDER BY create_time ASC, comment_id ASC
            """)
    List<Comment> getPendingComments();

    @Update("""
            UPDATE comment
            SET status = 0
            WHERE comment_id = #{commentId}
              AND status = 1
            """)
    int approveIfPending(@Param("commentId") Integer commentId);

    @Update("""
            UPDATE comment
            SET status = 2
            WHERE comment_id = #{commentId}
              AND status = 1
            """)
    int rejectIfPending(@Param("commentId") Integer commentId);

    @Update("UPDATE comment SET is_pinned = false, pinned_time = NULL WHERE video_id = #{videoId} AND is_pinned = true")
    int unpinAllByVideoId(@Param("videoId") Integer videoId);

    @Update("""
            UPDATE comment
            SET is_pinned = #{pinned},
                pinned_time = CASE WHEN #{pinned} THEN CURRENT_TIMESTAMP ELSE NULL END
            WHERE comment_id = #{commentId}
            """)
    int updatePinState(@Param("commentId") Integer commentId, @Param("pinned") boolean pinned);

    @Delete("""
            WITH RECURSIVE tree AS (
                SELECT comment_id FROM comment WHERE comment_id = #{commentId}
                UNION ALL
                SELECT c.comment_id FROM comment c INNER JOIN tree t ON c.parent_comment_id = t.comment_id
            )
            DELETE FROM comment WHERE comment_id IN (SELECT comment_id FROM tree)
            """)
    int deleteCommentSubtree(@Param("commentId") Integer commentId);

    @Delete("DELETE FROM comment WHERE video_id = #{videoId}")
    int deleteByVideoId(@Param("videoId") Integer videoId);

    @Select("SELECT MIN(create_time) FROM comment WHERE status = 1")
    LocalDateTime findOldestPendingTime();
}
