package com.o2o.mock;

import com.o2o.common.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;

/**
 * 读取 X-Mock-Scenario 并按接口声明的可用场景触发故障
 */
@Component
public class ScenarioHelper {

    public static final String HEADER = "X-Mock-Scenario";

    @Value("${o2o.mock.timeout-delay-ms:0}")
    private long timeoutDelayMs;

    public String current(HttpServletRequest request) {
        String value = request.getHeader(HEADER);
        return (value == null || value.isBlank()) ? "success" : value;
    }

    /**
     * 若当前场景在 supported 中则抛出对应业务异常，否则放行。
     */
    public void check(HttpServletRequest request, Scenario... supported) {
        String current = current(request).toLowerCase(Locale.ROOT).replace('_', '-');
        for (Scenario scenario : supported) {
            String name = scenario.name().toLowerCase(Locale.ROOT).replace('_', '-');
            if (name.equals(current) || scenario.getAlias().equals(current)) {
                if (scenario == Scenario.TIMEOUT && timeoutDelayMs > 0) {
                    try {
                        Thread.sleep(timeoutDelayMs);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                throw new BizException(scenario.getErrorCode(), scenario.getMessage());
            }
        }
    }

    public String[] supportedNames(Scenario... supported) {
        return Arrays.stream(supported).map(s -> s.getAlias())
                .toArray(String[]::new);
    }
}
