package com.o2o.mock.controller;

import com.o2o.common.ApiResponse;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.mock.MockData;
import com.o2o.mock.Scenario;
import com.o2o.mock.ScenarioHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 商品与营销：Banner、瀑布流、详情、库存、凑单、贺卡
 */
@RestController
@RequestMapping("/api/v1")
public class ProductController {

    private final MockData data;
    private final ScenarioHelper scenario;

    public ProductController(MockData data, ScenarioHelper scenario) {
        this.data = data;
        this.scenario = scenario;
    }

    @GetMapping("/banners")
    public ApiResponse<List<Map<String, Object>>> banners(
            @RequestParam(required = false) String position) {
        if (position == null || position.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "position is required");
        }
        return ApiResponse.ok("HOME_MIDDLE".equals(position) ?
                List.of(Map.of("id","6003","title","满29元免同城配送费",
                        "imageUrl","https://cdn.example.com/banner/mid-1.jpg","link","/pages/cart/cart")) : data.banners());
    }

    @GetMapping("/products")
    public ApiResponse<Map<String, Object>> products(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String warehouseId,
            @RequestParam(required = false) java.math.BigDecimal minPrice,
            @RequestParam(required = false) java.math.BigDecimal maxPrice) {
        return ApiResponse.ok(data.storefront(page,pageSize,keyword,categoryId,warehouseId,minPrice,maxPrice));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<Map<String, Object>> productDetail(@PathVariable String id) {
        return ApiResponse.ok(data.productDetail(id));
    }

    @GetMapping("/products/{id}/stock")
    public ApiResponse<Map<String, Object>> stock(@PathVariable String id,
                                                   @RequestParam(required = false) String warehouseId,
                                                   HttpServletRequest request) {
        scenario.check(request, Scenario.TIMEOUT, Scenario.BIZ_ERROR);
        if (warehouseId == null || warehouseId.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "warehouseId is required");
        }
        return ApiResponse.ok(data.stock(id, warehouseId));
    }

    @PostMapping("/cart/topup-suggest")
    public ApiResponse<Map<String, Object>> topup(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null || body.get("items") == null || body.get("warehouseId") == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "items and warehouseId are required");
        }
        return ApiResponse.ok(data.cart(body.get("items"),body.get("warehouseId").toString()));
    }

    @PostMapping("/greeting-cards")
    public ApiResponse<Map<String, Object>> greetingCard(@RequestBody(required = false) Map<String, Object> body) {
        String content = body == null ? null : String.valueOf(body.get("content"));
        if (content == null || content.isBlank() || content.codePointCount(0, content.length()) > 20) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "content must be 1-20 chars");
        }
        return ApiResponse.ok(Map.of("saved", true, "length", content.codePointCount(0, content.length()), "cardId", data.saveCard(content)));
    }
}
