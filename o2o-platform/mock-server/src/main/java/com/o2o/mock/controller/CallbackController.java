package com.o2o.mock.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.o2o.common.*;
import com.o2o.mock.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.function.Supplier;

@RestController
public class CallbackController {
    private final ScenarioHelper scenario;
    private final MockOrders orders;
    private final com.o2o.mock.MockSettlement book;
    private final String secret;
    private record Event(JsonNode body, Map<String,Object> result) {}
    private final Map<List<String>, Event> events = new HashMap<>();

    public CallbackController(ScenarioHelper scenario, MockOrders orders, com.o2o.mock.MockSettlement book,
            @Value("${o2o.callback.secret:" + CallbackSignUtil.DEFAULT_SECRET + "}") String secret) {
        this.scenario = scenario;
        this.orders = orders;
        this.book = book;
        this.secret = secret;
    }

    private static String field(JsonNode b, String name) {
        return b.path(name).asText("").trim();
    }

    private static String coordinate(JsonNode b, String name) {
        var value = b.path("location").path(name);
        return value.isNumber() ? Double.toString(value.asDouble()) : "";
    }

    private synchronized ApiResponse<?> receive(boolean valid, List<String> key, JsonNode body,
                                               Supplier<Map<String,Object>> action) {
        if (!valid) throw new InvalidSignature();
        Event previous = events.get(key);
        if (previous != null) {
            if (!previous.body.equals(body))
                throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT, "Event payload changed");
            return ApiResponse.ok(previous.result);
        }
        var result = action.get();
        events.put(key, new Event(body, result));
        return ApiResponse.ok(result);
    }

    private static class InvalidSignature extends RuntimeException {}

    @ExceptionHandler(InvalidSignature.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> invalidSignature() {
        return ApiResponse.fail(40002, "Invalid callback signature or timestamp");
    }

    @PostMapping("/api/v1/callbacks/payment")
    public ApiResponse<?> payment(@RequestBody JsonNode b, HttpServletRequest req) {
        String id = field(b,"payNo"), order = field(b,"orderNo"), result = field(b,"result"), amount = field(b,"amount");
        boolean valid = CallbackSignUtil.verify(secret, req.getHeader("X-Timestamp"), id, order, result, amount, req.getHeader("X-Sign"));
        return receive(valid, List.of("payment",id,result), b, () -> {
            scenario.check(req, Scenario.BIZ_ERROR, Scenario.STATE_CONFLICT);
            boolean paid = "SUCCESS".equals(result);
            orders.payment(order,id,amount,paid);
            return Map.of("received",true,"orderStatus",paid ? "WAIT_ACCEPT" : "PENDING_PAY","deliveryCreated",paid);
        });
    }

    @PostMapping("/api/v1/callbacks/refund")
    public ApiResponse<?> refund(@RequestBody JsonNode b, HttpServletRequest req) {
        String id = field(b,"refundNo"), order = field(b,"orderNo"), result = field(b,"result");
        boolean valid = CallbackSignUtil.verifyRefund(secret, req.getHeader("X-Timestamp"), id, order, result,
                field(b,"amount"),req.getHeader("X-Sign"));
        return receive(valid, List.of("refund",id,result), b, () ->
                Map.of("received",true,"orderStatus",orders.refund(order,id,field(b,"amount"),"SUCCESS".equals(result))));
    }

    @PostMapping("/api/v1/callbacks/delivery")
    public ApiResponse<?> delivery(@RequestBody JsonNode b, HttpServletRequest req) {
        String id = field(b,"deliveryNo"), status = field(b,"status"), time = field(b,"occurredAt");
        String lng = coordinate(b,"lng"), lat = coordinate(b,"lat");
        boolean valid = CallbackSignUtil.verifyDelivery(secret,req.getHeader("X-Timestamp"),id,status,time,lng,lat,req.getHeader("X-Sign"));
        return receive(valid,List.of("delivery",id,status,time,lng,lat),b,() -> {
            scenario.check(req,Scenario.TIMEOUT,Scenario.BIZ_ERROR);
            if (lng.isEmpty()!=lat.isEmpty()) throw new BizException(ErrorCode.INVALID_PARAMETER);
            orders.deliver(id,status,time,lng,lat);
            return Map.of("received",true,"status",status);
        });
    }

    @PostMapping("/api/v2/callbacks/profit-share")
    public ApiResponse<?> profitShare(@RequestBody JsonNode b, HttpServletRequest req) {
        String id = field(b,"shareNo"), order = field(b,"orderNo"), result = field(b,"result");
        List<String> parts = new ArrayList<>();
        for (var r : b.path("receivers"))
            parts.add(String.join("|",field(r,"partyType"),field(r,"merchantId"),field(r,"amount")));
        boolean valid = CallbackSignUtil.verifyProfitShare(secret,req.getHeader("X-Timestamp"),id,order,result,
                CallbackSignUtil.joinReceiversDigest(parts),req.getHeader("X-Sign"));
        return receive(valid,List.of("share",id,result),b,() -> {
            book.verify(order,id,parts);
            return Map.of("received",true,"shareStatus",result);
        });
    }
}
