package com.videohub.user.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PermissionMapper {

    @Insert("insert into user_permission(user_id, permission_id) values (#{userId}, #{permissionId}) on conflict (user_id, permission_id) do nothing")
    int setPermission(@Param("userId") Integer userId, @Param("permissionId") Integer permissionId);

    @Select("select permission_id from user_permission where user_id = #{userId} order by permission_id asc")
    List<Integer> getPermissionByUserId(@Param("userId") Integer userId);

    @Select("select count(*) > 0 from permission where permission_id = #{permissionId}")
    boolean existsPermission(@Param("permissionId") Integer permissionId);
}
