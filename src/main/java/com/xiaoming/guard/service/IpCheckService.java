package com.xiaoming.guard.service;

import com.xiaoming.guard.config.InterfaceGuardProperties;

import javax.servlet.http.HttpServletRequest;
import java.util.HashSet;
import java.util.Set;

/**
 * IP 检查服务
 */
public class IpCheckService {
    
    private final InterfaceGuardProperties properties;
    private final Set<String> blacklistSet;
    private final Set<String> whitelistSet;
    
    public IpCheckService(InterfaceGuardProperties properties) {
        this.properties = properties;
        this.blacklistSet = new HashSet<>(properties.getBlacklist());
        this.whitelistSet = new HashSet<>(properties.getWhitelist());
    }
    
    /**
     * 检查 IP 是否在黑名单中
     */
    public boolean isBlacklisted(String ip) {
        return blacklistSet.contains(ip);
    }
    
    /**
     * 检查 IP 是否在白名单中
     */
    public boolean isWhitelisted(String ip) {
        // 如果白名单为空，则允许所有 IP
        if (whitelistSet.isEmpty()) {
            return true;
        }
        return whitelistSet.contains(ip);
    }
    
    /**
     * 添加黑名单 IP
     */
    public void addToBlacklist(String ip) {
        blacklistSet.add(ip);
    }
    
    /**
     * 添加白名单 IP
     */
    public void addToWhitelist(String ip) {
        whitelistSet.add(ip);
    }
    
    /**
     * 从黑名单移除
     */
    public void removeFromBlacklist(String ip) {
        blacklistSet.remove(ip);
    }
    
    /**
     * 从白名单移除
     */
    public void removeFromWhitelist(String ip) {
        whitelistSet.remove(ip);
    }
    
    /**
     * 获取客户端 IP
     * @deprecated 请使用 {@link com.xiaoming.guard.util.IpUtils#getClientIp(HttpServletRequest)}
     */
    @Deprecated
    public String getClientIp(HttpServletRequest request) {
        return com.xiaoming.guard.util.IpUtils.getClientIp(request);
    }
}
