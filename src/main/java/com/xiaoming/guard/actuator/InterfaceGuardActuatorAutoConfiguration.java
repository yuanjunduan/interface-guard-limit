package com.xiaoming.guard.actuator;

import org.springframework.boot.actuate.autoconfigure.endpoint.condition.ConditionalOnAvailableEndpoint;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Interface Guard Actuator 自动配置
 */
@Configuration
@ConditionalOnClass(name = "org.springframework.boot.actuate.endpoint.annotation.Endpoint")
@ConditionalOnProperty(prefix = "management.endpoint.interfaceGuard", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InterfaceGuardActuatorAutoConfiguration {
    
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnAvailableEndpoint
    public InterfaceGuardEndpoint interfaceGuardEndpoint() {
        return new InterfaceGuardEndpoint();
    }
}
