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
}
