package com.videohub.user.mapper;

import com.videohub.user.pojo.User;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserMapper {

    @Select("select * from app_user where lower(username) = lower(#{username})")
    User findByUserName(@Param("username") String username);

    @Select("select user_id, username, password, must_reset_password from app_user")
    List<User> findAllUsersForMigration();

    @Insert("""
            INSERT INTO app_user (username, password, nickname, status, role_id, must_reset_password)
            VALUES (#{username}, #{password}, #{username}, 0, 1, false)
            ON CONFLICT (lower(username)) DO NOTHING
            """)
    int add(@Param("username") String username, @Param("password") String password);

    @Update("update app_user set nickname = #{nickname} where lower(username) = lower(#{username})")
    int update(User user);

    @Update("update app_user set avatar = #{avatarUrl} where lower(username) = lower(#{username})")
    int updateAvatar(@Param("avatarUrl") String avatarUrl, @Param("username") String username);

    @Update("""
            update app_user
            set password = #{password},
                must_reset_password = #{mustResetPassword}
            where lower(username) = lower(#{username})
            """)
    int updatePasswordByUsername(
            @Param("username") String username,
            @Param("password") String password,
            @Param("mustResetPassword") boolean mustResetPassword);

    @Update("""
            update app_user
            set password = #{password},
                must_reset_password = #{mustResetPassword}
            where user_id = #{userId}
            """)
    int updatePasswordByUserId(
            @Param("userId") Integer userId,
            @Param("password") String password,
            @Param("mustResetPassword") boolean mustResetPassword);

    @Select("select * from app_user where user_id = #{id}")
    User getByUserId(@Param("id") Integer id);

    @Select("""
            <script>
            select user_id, username, avatar, nickname, status, role_id
            from app_user
            where user_id in
            <foreach collection="userIds" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            order by user_id asc
            </script>
            """)
    List<User> findByUserIds(@Param("userIds") List<Integer> userIds);

    @Update("update app_user set status = 1 where user_id = #{userId}")
    int frozenUser(@Param("userId") Integer userId);

    @Update("update app_user set status = 0 where user_id = #{userId}")
    int thawUser(@Param("userId") Integer userId);

    @Select("select * from app_user where role_id = 1 order by user_id asc")
    List<User> getAllUser();

    @Insert("insert into user_permission(user_id, permission_id) values (#{userId}, #{permission}) on conflict (user_id, permission_id) do nothing")
    int addPermissions(@Param("userId") Integer userId, @Param("permission") Integer permission);

    @Delete("delete from user_permission where user_id = #{userId} and permission_id = #{permission}")
    int deletePermissions(@Param("userId") Integer userId, @Param("permission") Integer permission);
}
