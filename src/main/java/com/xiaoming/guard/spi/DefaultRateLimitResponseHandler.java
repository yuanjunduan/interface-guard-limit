package com.xiaoming.guard.spi;

import com.fasterxml.jackson.databind.ObjectMapper;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 默认限流响应处理器
 * 返回 JSON 格式的标准响应
 */
public class DefaultRateLimitResponseHandler implements RateLimitResponseHandler {
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json;charset=UTF-8");
        
        Map<String, Object> result = new HashMap<>();
        result.put("code", 429);
        result.put("message", message);
        result.put("timestamp", LocalDateTime.now().toString());
        result.put("path", request.getRequestURI());
        
        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
}
