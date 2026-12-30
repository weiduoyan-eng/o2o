package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.UserContext;
import com.o2o.trade.dto.ExportTaskResponse;
import com.o2o.trade.dto.StatementExportRequest;
import com.o2o.trade.dto.StatementItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * POST /api/v1/settlements/statements/export · 异步导出对账单（CSV / EXCEL）。
 * 提交即返回 taskId + PROCESSING，后台生成文件并写入站内消息通知下载链接。
 */
@Service
public class StatementExportService {

    private static final Logger log = LoggerFactory.getLogger(StatementExportService.class);
    private static final DateTimeFormatter PERIOD_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final List<String> HEADERS = List.of(
            "对账单号", "账期", "主体类型", "主体ID", "订单数", "流水笔数",
            "总额(元)", "有效记账额(元)", "冲销额(元)", "净额(元)", "状态");

    private final JdbcTemplate jdbc;
    private final SettlementStatementService statementService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "o2o-statement-export");
        t.setDaemon(true);
        return t;
    });

    @Value("${o2o.settlement.export.delay-ms:400}")
    private long delayMs;

    public StatementExportService(JdbcTemplate jdbc, SettlementStatementService statementService) {
        this.jdbc = jdbc;
        this.statementService = statementService;
    }

    public ExportTaskResponse submit(StatementExportRequest request, String idempotencyKey) {
        if (request == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "request body is required");
        }
        String period = clean(request.getPeriod());
        String partyId = clean(request.getPartyId());
        String format = clean(request.getFormat()).toUpperCase();
        if (period.isEmpty() || !isValidPeriod(period)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "period is required (yyyy-MM)");
        }
        if (!format.equals("CSV") && !format.equals("EXCEL")) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "format must be CSV or EXCEL");
        }
        String key = clean(idempotencyKey);
        if (!key.isEmpty()) {
            ExportTaskResponse existing = findByIdempotencyKey(key);
            if (existing != null) {
                return existing;
            }
        }

        long id = BusinessNumber.nextId();
        String taskId = BusinessNumber.next("EXP-");
        String operator = safeOperator();
        try {
            jdbc.update("INSERT INTO t_export_task (id, task_id, period, party_id, format, status, "
                            + "idempotency_key, created_by, created_at) VALUES (?, ?, ?, ?, ?, 'PROCESSING', ?, ?, ?)",
                    id, taskId, period, emptyToNull(partyId), format, emptyToNull(key), operator,
                    Timestamp.valueOf(LocalDateTime.now()));
        } catch (Exception e) {
            ExportTaskResponse existing = findByIdempotencyKey(key);
            if (existing != null) {
                return existing;
            }
            throw e;
        }

        Runnable job = () -> generate(taskId, period, emptyToNull(partyId), format);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { executor.execute(job); }
            });
        } else {
            executor.execute(job);
        }
        return ExportTaskResponse.submitted(taskId, period, emptyToNull(partyId), format);
    }

    public ExportTaskResponse detail(String taskId) {
        return load(taskId);
    }

    public DownloadFile download(String taskId) {
        ExportTaskResponse task = load(taskId);
        if (!"SUCCESS".equals(task.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "export task is not ready: " + task.getStatus());
        }
        byte[] content = jdbc.queryForObject("SELECT content FROM t_export_task WHERE task_id = ?",
                (rs, n) -> rs.getBytes("content"), taskId);
        if (content == null || content.length == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "export file content missing");
        }
        String type = "CSV".equals(task.getFormat())
                ? "text/csv; charset=UTF-8"
                : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        return new DownloadFile(task.getFileName(), type, content);
    }

    private void generate(String taskId, String period, String partyId, String format) {
        try {
            if (delayMs > 0) {
                Thread.sleep(delayMs);
            }
            StatementPageLike data = statementPage(period, partyId);
            List<List<String>> rows = new ArrayList<>();
            rows.add(HEADERS);
            for (StatementItem item : data.items()) {
                rows.add(List.of(item.getStatementNo(), item.getPeriod(), item.getPartyType(), item.getPartyId(),
                        String.valueOf(item.getOrderCount()), String.valueOf(item.getItemCount()),
                        item.getGrossAmount(), item.getLedgeredAmount(), item.getRollbackedAmount(),
                        item.getNetAmount(), item.getStatus()));
            }
            String fileName;
            byte[] bytes;
            if ("CSV".equals(format)) {
                fileName = "对账单_" + period.replace("-", "") + ".csv";
                StringBuilder csv = new StringBuilder("\uFEFF");
                for (List<String> row : rows) {
                    for (int i = 0; i < row.size(); i++) {
                        if (i > 0) csv.append(',');
                        csv.append(csvCell(row.get(i)));
                    }
                    csv.append("\r\n");
                }
                bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
            } else {
                fileName = "对账单_" + period.replace("-", "") + ".xlsx";
                bytes = SimpleXlsxWriter.write("多方对账单", rows);
            }
            String notify = "对账单导出完成：" + fileName + "（" + data.items().size() + " 条），请通过下载链接获取。";
            jdbc.update("UPDATE t_export_task SET status = 'SUCCESS', file_name = ?, row_count = ?, content = ?, "
                            + "notify_channel = 'IN_APP', notify_content = ?, finished_at = ? WHERE task_id = ?",
                    fileName, data.items().size(), bytes, notify,
                    Timestamp.valueOf(LocalDateTime.now()), taskId);
            log.info("Statement export finished: taskId={}, format={}, rows={}", taskId, format, data.items().size());
        } catch (Exception e) {
            log.error("Statement export failed: taskId={}", taskId, e);
            try {
                jdbc.update("UPDATE t_export_task SET status = 'FAILED', fail_reason = ?, finished_at = ? "
                        + "WHERE task_id = ?", truncate(e.getMessage()), Timestamp.valueOf(LocalDateTime.now()), taskId);
            } catch (Exception ignored) {
                log.warn("Failed to persist export failure for {}", taskId, ignored);
            }
        }
    }

    private StatementPageLike statementPage(String period, String partyId) {
        var page = statementService.query(period, partyId, 1, 100);
        return new StatementPageLike(page.getList());
    }

    private record StatementPageLike(List<StatementItem> items) {}

    private ExportTaskResponse findByIdempotencyKey(String key) {
        if (key.isEmpty()) {
            return null;
        }
        List<ExportTaskResponse> list = jdbc.query(
                "SELECT task_id FROM t_export_task WHERE idempotency_key = ?",
                (rs, n) -> load(rs.getString("task_id")), key);
        return list.isEmpty() ? null : list.get(0);
    }

    private ExportTaskResponse load(String taskId) {
        List<ExportTaskResponse> list = jdbc.query(
                "SELECT task_id, period, party_id, format, status, file_name, row_count, "
                        + "notify_channel, notify_content, fail_reason, created_at, finished_at "
                        + "FROM t_export_task WHERE task_id = ?",
                (rs, n) -> new ExportTaskResponse(
                        rs.getString("task_id"), rs.getString("status"),
                        rs.getString("period"), rs.getString("party_id"), rs.getString("format"),
                        rs.getString("file_name"), rs.getInt("row_count"),
                        "SUCCESS".equals(rs.getString("status"))
                                ? "/api/v1/settlements/statements/export/" + rs.getString("task_id") + "/download" : null,
                        rs.getString("notify_channel"), rs.getString("notify_content"),
                        rs.getString("fail_reason"), fmt(rs.getTimestamp("created_at")),
                        fmt(rs.getTimestamp("finished_at"))),
                taskId);
        if (list.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "export task not found: " + taskId);
        }
        return list.get(0);
    }

    private static String fmt(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private static String csvCell(String value) {
        String s = value == null ? "" : value;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String truncate(String value) {
        if (value == null) return "unknown error";
        return value.length() > 240 ? value.substring(0, 240) : value;
    }

    private static String safeOperator() {
        try {
            return UserContext.userId();
        } catch (Exception e) {
            return "HQ";
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isValidPeriod(String value) {
        if (!value.matches("\\d{4}-(0[1-9]|1[0-2])")) {
            return false;
        }
        try {
            java.time.YearMonth.parse(value, PERIOD_FMT);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public record DownloadFile(String fileName, String contentType, byte[] content) {}
}
