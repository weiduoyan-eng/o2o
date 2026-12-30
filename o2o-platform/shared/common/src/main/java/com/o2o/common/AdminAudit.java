package com.o2o.common;

import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;

public final class AdminAudit {
    private AdminAudit() {}

    public static void record(JdbcTemplate jdbc, String action, String detail) {
        var actor = UserContext.get();
        String trace = MDC.get("traceId");
        jdbc.update("INSERT INTO t_op_log(id,operator,operator_role,action,remark,trace_id) VALUES(?,?,?,?,?,?)",
                ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE), actor.userId(), actor.role().name(),
                action, detail, trace == null || trace.length()>64 ? null : trace);
    }
}
