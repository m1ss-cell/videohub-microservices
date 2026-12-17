package com.videohub.community.mapper;

import com.videohub.community.pojo.Scrolling;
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
public interface ScrollingMapper {

    @Insert("""
            INSERT INTO scrolling (video_id, content, create_time, color, status, video_time)
            VALUES (#{videoId}, #{content}, #{createTime}, #{color}, #{status}, #{videoTime})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "scrollingId", keyColumn = "scrolling_id")
    int insert(Scrolling scrolling);

    @Select("SELECT * FROM scrolling WHERE scrolling_id = #{scrollingId}")
    Scrolling getById(@Param("scrollingId") Integer scrollingId);

    @Select("""
            SELECT * FROM scrolling
            WHERE video_id = #{videoId}
              AND status = 0
            ORDER BY video_time ASC, scrolling_id ASC
            """)
    List<Scrolling> getApprovedByVideoId(@Param("videoId") Integer videoId);

    @Select("""
            SELECT * FROM scrolling
            WHERE status = 1
            ORDER BY create_time ASC, scrolling_id ASC
            """)
    List<Scrolling> getPendingScrollings();

    @Update("""
            UPDATE scrolling
            SET status = 0
            WHERE scrolling_id = #{scrollingId}
              AND status = 1
            """)
    int approveIfPending(@Param("scrollingId") Integer scrollingId);

    @Update("""
            UPDATE scrolling
            SET status = 2
            WHERE scrolling_id = #{scrollingId}
              AND status = 1
            """)
    int rejectIfPending(@Param("scrollingId") Integer scrollingId);

    @Delete("DELETE FROM scrolling WHERE video_id = #{videoId}")
    int deleteByVideoId(@Param("videoId") Integer videoId);

    @Select("SELECT MIN(create_time) FROM scrolling WHERE status = 1")
    LocalDateTime findOldestPendingTime();
}
