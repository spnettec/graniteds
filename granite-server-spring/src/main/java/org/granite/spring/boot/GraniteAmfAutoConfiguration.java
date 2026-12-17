// SPDX-License-Identifier: LGPL-2.1-or-later
package org.granite.spring.boot;

import java.util.Map;

import org.granite.messaging.amf.process.AMF3MessageInterceptor;
import org.granite.spring.ServerFilter;
import org.granite.spring.SpringGraniteConfig;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.util.Assert;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;

/**
 * Explicit opt-in for the HTTP AMF endpoint. Existing XML configurations take precedence.
 * The application supplies the SecurityService, including its operation authorization policy.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "graniteds.amf", name = "enabled", havingValue = "true")
@ConditionalOnMissingBean({ServerFilter.class, SpringGraniteConfig.class})
public class GraniteAmfAutoConfiguration {

    @Bean
    SpringGraniteConfig springGraniteConfig() {
        return new SpringGraniteConfig();
    }

    @Bean
    ServerFilter graniteAmfHandler(SpringGraniteConfig config,
            @Value("${graniteds.amf.destination:server}") String destination,
            ObjectProvider<AMF3MessageInterceptor> interceptor) {
        Assert.hasText(destination, "graniteds.amf.destination is required");
        var handler = new ServerFilter();
        handler.setTide(true);
        handler.setType(destination);
        interceptor.ifAvailable(handler::setAmf3MessageInterceptor);
        return handler;
    }

    @Bean
    SimpleUrlHandlerMapping graniteAmfMapping(ServerFilter handler,
            @Value("${graniteds.amf.path:/graniteamf/amf.txt}") String path) {
        Assert.isTrue(path.startsWith("/") && !path.contains("*") && !path.contains("{") && !path.contains("?"),
                "graniteds.amf.path must be an absolute servlet path without patterns");
        return new SimpleUrlHandlerMapping(Map.of(path, handler), -1);
    }
}
