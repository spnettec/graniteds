/**
 *   GRANITE DATA SERVICES
 *   Copyright (C) 2006-2015 GRANITE DATA SERVICES S.A.S.
 *
 *   This file is part of the Granite Data Services Platform.
 *
 *   Granite Data Services is free software; you can redistribute it and/or
 *   modify it under the terms of the GNU Lesser General Public
 *   License as published by the Free Software Foundation; either
 *   version 2.1 of the License, or (at your option) any later version.
 *
 *   Granite Data Services is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser
 *   General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 *   License along with this library; if not, write to the Free Software
 *   Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301,
 *   USA, or see <http://www.gnu.org/licenses/>.
 */
package org.granite.spring;

import java.io.IOException;

import jakarta.servlet.ServletContext;
import org.granite.config.AbstractFrameworkGraniteConfig;
import org.granite.messaging.amf.io.AMF3DeserializerSecurizer;
import org.granite.messaging.service.ExceptionConverter;
import org.granite.messaging.service.security.SecurityService;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.web.context.ServletContextAware;
import org.xml.sax.SAXException;

public class SpringGraniteConfig extends AbstractFrameworkGraniteConfig
        implements InitializingBean, ServletContextAware, ApplicationContextAware {

    private ServletContext servletContext;
    private ApplicationContext applicationContext;

    @Override
    public void afterPropertiesSet() throws IOException, SAXException {
        // Resolve the policy before registering any configuration in the servlet context.
        SecurityService security = applicationContext.getBean(SecurityService.class);
        init(servletContext, "org/granite/spring/granite-config-spring.xml");
        getGraniteConfig().setSecurityService(security);
        applicationContext.getBeanProvider(AMF3DeserializerSecurizer.class)
                .ifAvailable(getGraniteConfig()::setAmf3DeserializerSecurizer);
        for (ExceptionConverter converter : applicationContext.getBeansOfType(ExceptionConverter.class).values())
            getGraniteConfig().registerExceptionConverter(converter, true);
    }

    @Override
    public void setServletContext(ServletContext servletContext) {
        this.servletContext = servletContext;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }
}
