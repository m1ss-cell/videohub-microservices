package com.videohub.community.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InteractionMapper {

    @Insert("""
            INSERT INTO video_interaction (video_id, user_id, interaction_type)
            VALUES (#{videoId}, #{userId}, #{type})
            ON CONFLICT (video_id, user_id, interaction_type) DO NOTHING
            """)
    int insertInteraction(
            @Param("videoId") Integer videoId,
            @Param("userId") Integer userId,
            @Param("type") String type);

    @Delete("""
            DELETE FROM video_interaction
            WHERE video_id = #{videoId}
              AND user_id = #{userId}
              AND interaction_type = #{type}
            """)
    int deleteInteraction(
            @Param("videoId") Integer videoId,
            @Param("userId") Integer userId,
            @Param("type") String type);

    @Select("""
            SELECT COUNT(*) FROM video_interaction
            WHERE video_id = #{videoId}
              AND user_id = #{userId}
              AND interaction_type = #{type}
            """)
    int existsInteraction(
            @Param("videoId") Integer videoId,
            @Param("userId") Integer userId,
            @Param("type") String type);

    @Select("""
            SELECT COUNT(*) FROM video_interaction
            WHERE video_id = #{videoId}
              AND interaction_type = #{type}
            """)
    long countByVideoAndType(@Param("videoId") Integer videoId, @Param("type") String type);

    @Delete("DELETE FROM video_interaction WHERE video_id = #{videoId}")
    int deleteByVideoId(@Param("videoId") Integer videoId);
}
