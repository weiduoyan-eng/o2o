package com.o2o.trade.dto;

import java.util.List;

/**
 * GET /api/v1/admin/audit-logs · 操作审计日志分页响应。
 * 合并状态机流转日志（t_order_status_log）与后台操作审计（t_op_log），
 * 基础字段对齐文档与 mock：id / orderNo / fromStatus / toStatus / operator / remark / createdAt。
 */
public record AuditLogPageResponse(
        int page,
        int pageSize,
        long total,
        List<AuditLogItem> list
) {
    public record AuditLogItem(
            String id,
            String orderNo,
            String fromStatus,
            String toStatus,
            String operator,
            String operatorRole,
            String action,
            String remark,
            String traceId,
            String source,
            String createdAt
    ) {}
}
