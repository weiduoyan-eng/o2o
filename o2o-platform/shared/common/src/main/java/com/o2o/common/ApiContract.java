package com.o2o.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.util.Locale;


/** Validates the request keywords used by the bundled contract. */
@Component
public final class ApiContract {
    private final JsonNode spec;
    private final AntPathMatcher matcher = new AntPathMatcher();

    ApiContract(ObjectMapper mapper) throws IOException {
        try (var stream = new ClassPathResource("openapi.yaml").getInputStream()) {
            Object document = new Yaml(new SafeConstructor(new LoaderOptions())).load(stream);
            spec = mapper.valueToTree(document);
        }
    }

    public JsonNode example(String operationId) {
        for (var path : spec.path("paths")) {
            for (var op : path) {
                if (operationId.equals(op.path("operationId").asText()))
                    return op.at("/responses/200/content/application~1json/example/data").deepCopy();
            }
        }
        throw new IllegalArgumentException(operationId);
    }

    private JsonNode resolve(JsonNode node) {
        return node.has("$ref") ? spec.at(node.get("$ref").asText().substring(1)) : node;
    }

    JsonNode operation(HttpServletRequest request) {
        var paths = spec.path("paths").fields();
        while (paths.hasNext()) {
            var path = paths.next();
            if (!matcher.match(path.getKey(), request.getRequestURI())) continue;
            JsonNode op = path.getValue().get(request.getMethod().toLowerCase(Locale.ROOT));
            if (op == null) continue;
            for (JsonNode raw : op.path("parameters")) {
                JsonNode param = resolve(raw);
                if (!"query".equals(param.path("in").asText())) continue;
                String name = param.get("name").asText();
                String value = request.getParameter(name);
                if (value == null && !param.path("required").asBoolean()) continue;
                JsonNode schema = param.path("schema");
                if (value == null) throw new IllegalArgumentException(name);
                JsonNode converted = switch (schema.path("type").asText()) {
                    case "number" -> com.fasterxml.jackson.databind.node.DoubleNode.valueOf(Double.parseDouble(value));
                    case "integer" -> com.fasterxml.jackson.databind.node.IntNode.valueOf(Integer.parseInt(value));
                    default -> com.fasterxml.jackson.databind.node.TextNode.valueOf(value);
                };
                validate(schema, converted, name);
            }
            return op;
        }
        return null;
    }

    void body(JsonNode op, JsonNode value) {
        JsonNode body = op.path("requestBody");
        if (value == null && !body.path("required").asBoolean()) return;
        validate(body.at("/content/application~1json/schema"), value, "body");
    }

    private void validate(JsonNode raw, JsonNode value, String path) {
        JsonNode rule = resolve(raw);
        if (value == null || value.isNull()) throw new IllegalArgumentException(path);
        for (var part : rule.path("allOf")) validate(part, value, path);
        boolean valid = switch (rule.path("type").asText()) {
            case "object" -> value.isObject();
            case "array" -> value.isArray() && value.size() >= rule.path("minItems").asInt()
                    && value.size() <= rule.path("maxItems").asInt(Integer.MAX_VALUE);
            case "string" -> value.isTextual() && !value.asText().isBlank()
                    && value.asText().codePointCount(0, value.asText().length()) <= rule.path("maxLength").asInt(Integer.MAX_VALUE)
                    && (!rule.has("pattern") || value.asText().matches(rule.get("pattern").asText()));
            case "boolean" -> value.isBoolean();
            case "integer", "number" -> value.isNumber() && Double.isFinite(value.asDouble())
                    && (!"integer".equals(rule.get("type").asText()) || value.isIntegralNumber())
                    && value.asDouble() >= rule.path("minimum").asDouble(-Double.MAX_VALUE)
                    && value.asDouble() <= rule.path("maximum").asDouble(Double.MAX_VALUE);
            default -> true;
        };
        if (!valid) throw new IllegalArgumentException(path);
        if (rule.has("enum")) {
            boolean match = false;
            for (var choice : rule.get("enum")) match |= choice.equals(value);
            if (!match) throw new IllegalArgumentException(path);
        }
        for (var key : rule.path("required")) {
            if (!value.hasNonNull(key.asText())) throw new IllegalArgumentException(path + "." + key.asText());
        }
        rule.path("properties").fields().forEachRemaining(field -> {
            if (value.has(field.getKey())) validate(field.getValue(), value.get(field.getKey()), path + "." + field.getKey());
        });
        if (rule.has("items")) for (var item : value) validate(rule.get("items"), item, path + "[]");
    }
}
