package com.videohub.community.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FollowMapper {

    @Select("SELECT follower_id FROM follow WHERE following_id = #{userId} ORDER BY follow_id DESC")
    List<Integer> getFollower(@Param("userId") Integer userId);

    @Select("SELECT following_id FROM follow WHERE follower_id = #{userId} ORDER BY follow_id DESC")
    List<Integer> getFollowing(@Param("userId") Integer userId);

    @Select("SELECT COUNT(*) FROM follow WHERE follower_id = #{followerId} AND following_id = #{followingId}")
    int existsFollow(@Param("followerId") Integer followerId, @Param("followingId") Integer followingId);

    @Insert("""
            INSERT INTO follow (follower_id, following_id)
            VALUES (#{followerId}, #{followingId})
            ON CONFLICT (follower_id, following_id) DO NOTHING
            """)
    int insertFollow(@Param("followerId") Integer followerId, @Param("followingId") Integer followingId);

    @Delete("DELETE FROM follow WHERE follower_id = #{followerId} AND following_id = #{followingId}")
    int deleteFollow(@Param("followerId") Integer followerId, @Param("followingId") Integer followingId);
}
