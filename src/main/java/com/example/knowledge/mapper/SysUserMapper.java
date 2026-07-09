package com.example.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.knowledge.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Optional;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("SELECT * FROM sys_users WHERE username = #{username} AND enabled = 1 LIMIT 1")
    Optional<SysUser> findByUsername(@Param("username") String username);

    @Select("SELECT * FROM sys_users WHERE tenant_id = #{tenantId} AND username = #{username} AND enabled = 1 LIMIT 1")
    Optional<SysUser> findByTenantIdAndUsername(@Param("tenantId") String tenantId, @Param("username") String username);
}
