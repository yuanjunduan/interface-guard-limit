package com.xiaoming.guard.util;

import javax.servlet.http.HttpServletRequest;

/**
 * IP 工具类
 * 提供获取客户端 IP 等常用 IP 相关功能
 */
public class IpUtils {
    
    private static final String UNKNOWN = "unknown";
    
    /**
     * 获取客户端真实 IP 地址
     * 支持多级代理、负载均衡等场景
     * 
     * 检查顺序：
     * 1. X-Forwarded-For (常见代理)
     * 2. Proxy-Client-IP (Apache WebLogic)
     * 3. WL-Proxy-Client-IP (WebLogic)
     * 4. HTTP_CLIENT_IP (部分代理)
     * 5. HTTP_X_FORWARDED_FOR (部分代理)
     * 6. request.getRemoteAddr() (直接连接)
     * 
     * @param request HTTP 请求
     * @return 客户端 IP 地址
     */
    public static String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        
        if (isEmptyIp(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (isEmptyIp(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (isEmptyIp(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (isEmptyIp(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (isEmptyIp(ip)) {
            ip = request.getRemoteAddr();
        }
        
        // 处理多级代理，取第一个 IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        
        return ip;
    }
    
    /**
     * 检查 IP 是否为空或未知
     * 
     * @param ip IP 地址
     * @return true 如果 IP 为空或未知
     */
    private static boolean isEmptyIp(String ip) {
        return ip == null || ip.isEmpty() || UNKNOWN.equalsIgnoreCase(ip);
    }
    
    /**
     * 验证 IP 地址格式是否合法
     * 支持 IPv4 和 IPv6
     * 
     * @param ip IP 地址
     * @return true 如果 IP 格式合法
     */
    public static boolean isValidIp(String ip) {
        if (ip == null || ip.isEmpty()) {
            return false;
        }
        
        // IPv4 验证
        if (ip.contains(".")) {
            return isValidIpv4(ip);
        }
        
        // IPv6 验证
        if (ip.contains(":")) {
            return isValidIpv6(ip);
        }
        
        return false;
    }
    
    /**
     * 验证 IPv4 地址
     */
    private static boolean isValidIpv4(String ip) {
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        
        for (String part : parts) {
            try {
                int num = Integer.parseInt(part);
                if (num < 0 || num > 255) {
                    return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 验证 IPv6 地址（简化验证）
     */
    private static boolean isValidIpv6(String ip) {
        // 简化验证：检查是否包含至少两个冒号
        return ip.split(":").length >= 2;
    }
    
    /**
     * 检查 IP 是否为内网 IP
     * 
     * @param ip IP 地址
     * @return true 如果是内网 IP
     */
    public static boolean isInternalIp(String ip) {
        if (ip == null || ip.isEmpty()) {
            return false;
        }
        
        // 本地地址
        if ("127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            return true;
        }
        
        // 10.x.x.x
        if (ip.startsWith("10.")) {
            return true;
        }
        
        // 172.16.x.x - 172.31.x.x
        if (ip.startsWith("172.")) {
            String[] parts = ip.split("\\.");
            if (parts.length >= 2) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    if (second >= 16 && second <= 31) {
                        return true;
                    }
                } catch (NumberFormatException e) {
                    return false;
                }
            }
        }
        
        // 192.168.x.x
        if (ip.startsWith("192.168.")) {
            return true;
        }
        
        return false;
    }
}
