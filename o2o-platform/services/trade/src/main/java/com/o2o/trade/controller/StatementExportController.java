package com.o2o.trade.controller;

import com.o2o.common.IdempotencyFilter;

import com.o2o.common.ApiResponse;
import com.o2o.common.RequireRole;
import com.o2o.common.Role;
import com.o2o.trade.dto.ExportTaskResponse;
import com.o2o.trade.dto.StatementExportRequest;
import com.o2o.trade.service.StatementExportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * POST /api/v1/settlements/statements/export · 异步导出对账单（CSV / EXCEL）。
 * 配套提供任务状态查询与文件下载接口，承接「完成后通过消息通知下载链接」。
 */
@RestController
@RequestMapping("/api/v1/settlements/statements/export")
public class StatementExportController {

    private final StatementExportService exportService;

    public StatementExportController(StatementExportService exportService) {
        this.exportService = exportService;
    }

    @PostMapping
    @RequireRole(Role.HQ)
    public ApiResponse<ExportTaskResponse> submit(
            @RequestBody(required = false) StatementExportRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ApiResponse.ok(exportService.submit(request, IdempotencyFilter.scopedKey(idempotencyKey, "statements/export")));
    }

    @GetMapping("/{taskId}")
    @RequireRole(Role.HQ)
    public ApiResponse<ExportTaskResponse> detail(@PathVariable String taskId) {
        return ApiResponse.ok(exportService.detail(taskId));
    }

    @GetMapping("/{taskId}/download")
    @RequireRole(Role.HQ)
    public ResponseEntity<byte[]> download(@PathVariable String taskId) {
        StatementExportService.DownloadFile file = exportService.download(taskId);
        String encoded = URLEncoder.encode(file.fileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.content().length)
                .body(file.content());
    }
}
