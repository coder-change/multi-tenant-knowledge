package com.example.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.knowledge.entity.UsageLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface UsageLogMapper extends BaseMapper<UsageLog> {

    /** 统计某租户指定操作在某时间点之后的次数（用于月度问答配额） */
    @Select("SELECT COUNT(*) FROM usage_logs " +
            "WHERE tenant_id = #{tenantId} AND operation = #{operation} AND created_at >= #{startTime}")
    long countByTenantIdAndOperationAndCreatedAtAfter(@Param("tenantId") String tenantId,
                                                       @Param("operation") String operation,
                                                       @Param("startTime") LocalDateTime startTime);

    /** 统计某租户某操作在时间区间的总 token 数 */
    @Select("SELECT COALESCE(SUM(tokens_used), 0) FROM usage_logs " +
            "WHERE tenant_id = #{tenantId} AND operation = #{operation} " +
            "AND created_at >= #{start} AND created_at <= #{end}")
    long sumTokensByOperation(@Param("tenantId") String tenantId,
                              @Param("operation") String operation,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end);

    /** 统计某租户某操作在时间区间的次数 */
    @Select("SELECT COUNT(*) FROM usage_logs " +
            "WHERE tenant_id = #{tenantId} AND operation = #{operation} " +
            "AND created_at >= #{start} AND created_at <= #{end}")
    long countByOperation(@Param("tenantId") String tenantId,
                          @Param("operation") String operation,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end);
}
