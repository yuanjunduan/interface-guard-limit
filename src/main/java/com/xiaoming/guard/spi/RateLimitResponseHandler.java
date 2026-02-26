package com.xiaoming.guard.spi;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 限流响应处理器接口
 * 用于自定义限流触发时的响应方式
 * 
 * 实现类可以通过 @Bean 注入 Spring 容器，自动生效
 */
@FunctionalInterface
public interface RateLimitResponseHandler {
    
    /**
     * 处理限流响应
     * 
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param message 提示消息
     * @throws IOException IO 异常
     */
    void handle(HttpServletRequest request, HttpServletResponse response, String message) throws IOException;
}
