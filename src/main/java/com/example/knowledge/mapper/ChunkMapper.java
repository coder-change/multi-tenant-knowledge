package com.example.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.knowledge.entity.Chunk;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ChunkMapper extends BaseMapper<Chunk> {

    @Select("SELECT * FROM document_chunks WHERE document_id = #{documentId}")
    List<Chunk> findByDocumentId(@Param("documentId") String documentId);

    @Delete("DELETE FROM document_chunks WHERE document_id = #{documentId}")
    void deleteByDocumentId(@Param("documentId") String documentId);

    /**
     * 关键词检索：对 content 做多关键词 OR LIKE 匹配，按命中次数降序。
     *
     * @param tenantId 租户隔离
     * @param keywords 已分词的关键词列表（非空）
     * @param limit    返回条数上限
     */
    @Select({
            "<script>",
            "SELECT c.* FROM document_chunks c",
            "WHERE c.tenant_id = #{tenantId}",
            "AND (",
            "  <foreach collection='keywords' item='kw' separator=' OR '>",
            "    c.content LIKE CONCAT('%', #{kw}, '%')",
            "  </foreach>",
            ")",
            "ORDER BY",
            "  (",
            "    <foreach collection='keywords' item='kw' separator=' + '>",
            "      CASE WHEN c.content LIKE CONCAT('%', #{kw}, '%') THEN 1 ELSE 0 END",
            "    </foreach>",
            "  ) DESC,",
            "  c.created_at DESC",
            "LIMIT #{limit}",
            "</script>"
    })
    List<Chunk> searchByKeywords(@Param("tenantId") String tenantId,
                                 @Param("keywords") List<String> keywords,
                                 @Param("limit") int limit);
}
