package com.o2o.mock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * OpenAPI 契约 Mock Server 启动入口
 */
@SpringBootApplication(scanBasePackages = "com.o2o")
public class MockServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(MockServerApplication.class, args);
    }
}
