package com.example.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.knowledge.entity.Document;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Optional;

@Mapper
public interface DocumentMapper extends BaseMapper<Document> {

    @Select("SELECT * FROM documents WHERE tenant_id = #{tenantId} AND content_hash = #{contentHash} AND deleted = 0 LIMIT 1")
    Optional<Document> findByTenantIdAndContentHash(@Param("tenantId") String tenantId, @Param("contentHash") String contentHash);

    @Select("SELECT * FROM documents WHERE tenant_id = #{tenantId} AND status = #{status} AND deleted = 0")
    List<Document> findByTenantIdAndStatus(@Param("tenantId") String tenantId, @Param("status") String status);

    @Select("SELECT COUNT(*) FROM documents WHERE tenant_id = #{tenantId} AND deleted = 0")
    long countByTenantId(@Param("tenantId") String tenantId);

    @Select("SELECT COALESCE(SUM(file_size), 0) FROM documents WHERE tenant_id = #{tenantId} AND deleted = 0")
    long sumFileSizeByTenantId(@Param("tenantId") String tenantId);

    /**
     * 原始查询（绕过 MyBatis-Plus 的 @TableLogic 过滤、逻辑删除插件等）
     * 用于异步处理时排查文档不可见问题
     */
    @Select("SELECT * FROM documents WHERE id = #{id}")
    Optional<Document> findRawById(@Param("id") Long id);
}
