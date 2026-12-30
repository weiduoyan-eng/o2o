package com.o2o.trade.dto;

/**
 * 异步导出任务状态与通知详情。
 */
public class ExportTaskResponse {
    private String taskId;
    private String status;
    private String period;
    private String partyId;
    private String format;
    private String fileName;
    private int rowCount;
    private String downloadUrl;
    private String notifyChannel;
    private String notifyContent;
    private String failReason;
    private String createdAt;
    private String finishedAt;

    public ExportTaskResponse(String taskId, String status, String period, String partyId, String format,
                              String fileName, int rowCount, String downloadUrl, String notifyChannel,
                              String notifyContent, String failReason, String createdAt, String finishedAt) {
        this.taskId = taskId;
        this.status = status;
        this.period = period;
        this.partyId = partyId;
        this.format = format;
        this.fileName = fileName;
        this.rowCount = rowCount;
        this.downloadUrl = downloadUrl;
        this.notifyChannel = notifyChannel;
        this.notifyContent = notifyContent;
        this.failReason = failReason;
        this.createdAt = createdAt;
        this.finishedAt = finishedAt;
    }

    public static ExportTaskResponse submitted(String taskId, String period, String partyId, String format) {
        return new ExportTaskResponse(taskId, "PROCESSING", period, partyId, format,
                null, 0, null, null, null, null, null, null);
    }

    public String getTaskId() {
        return taskId;
    }

    public String getStatus() {
        return status;
    }

    public String getPeriod() {
        return period;
    }

    public String getPartyId() {
        return partyId;
    }

    public String getFormat() {
        return format;
    }

    public String getFileName() {
        return fileName;
    }

    public int getRowCount() {
        return rowCount;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public String getNotifyChannel() {
        return notifyChannel;
    }

    public String getNotifyContent() {
        return notifyContent;
    }

    public String getFailReason() {
        return failReason;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getFinishedAt() {
        return finishedAt;
    }
}
