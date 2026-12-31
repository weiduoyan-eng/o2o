package com.o2o.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** JSON bridge for provider sandboxes. The bridge must implement its idempotency contract. */
@Component
public class SandboxChannels {
    private final Environment environment;
    private final ObjectMapper json;
    private final HttpClient http;
    private final Duration timeout;
    private final String mode;

    public SandboxChannels(Environment environment, ObjectMapper json) {
        this.environment = environment;
        this.json = json;
        this.mode = environment.getProperty("o2o.channels.mode","mock");
        if (!mode.equals("mock") && !mode.equals("sandbox")) throw new IllegalArgumentException("Invalid channel mode");
        this.timeout = Duration.ofMillis(environment.getProperty("o2o.channels.timeout-ms",Integer.class,1500));
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public boolean enabled() { return "sandbox".equals(mode); }

    public JsonNode call(String channel, String action, String key, Object data) {
        String url = environment.getProperty("o2o.channels."+channel+".url","");
        if (!enabled() || url.isBlank()) throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Channel not configured");
        URI uri = URI.create(url);
        if (!"https".equals(uri.getScheme()) && !("http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost())))
            throw new IllegalArgumentException("Channel requires HTTPS or loopback HTTP");
        ErrorCode error = ErrorCode.THIRD_PARTY_UNAVAILABLE;
        try {
            var request = HttpRequest.newBuilder(uri).timeout(timeout)
                    .header("Content-Type","application/json").header("Idempotency-Key",key);
            String token = environment.getProperty("o2o.channels."+channel+".token","");
            if (!token.isBlank()) request.header("Authorization","Bearer "+token);
            var message = request.POST(HttpRequest.BodyPublishers.ofString(
                    json.writeValueAsString(Map.of("action",action,"data",data)))).build();
            for (int attempt=1; attempt<=2; attempt++) {
                try {
                    var response = http.send(message,HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode()==200) {
                        var result = json.readTree(response.body());
                        if (result == null || !result.isObject())
                            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid sandbox response");
                        return result;
                    }
                    if (response.statusCode()!=502 && response.statusCode()!=503 && response.statusCode()!=504) break;
                    error = response.statusCode()==504 ? ErrorCode.THIRD_PARTY_TIMEOUT : ErrorCode.THIRD_PARTY_UNAVAILABLE;
                } catch (HttpTimeoutException expired) {
                    error = ErrorCode.THIRD_PARTY_TIMEOUT;
                } catch (IOException unavailable) {
                    error = ErrorCode.THIRD_PARTY_UNAVAILABLE;
                }
                if (attempt==1) Thread.sleep(50);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException invalid) {
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid channel request");
        }
        throw new BizException(error,"Channel request did not complete");
    }

    public static String requireText(JsonNode node, String field) {
        String value = node.path(field).asText("");
        if (value.isBlank()) throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Missing channel response field");
        return value;
    }
}
