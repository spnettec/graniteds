/**
 *   GRANITE DATA SERVICES
 *   Copyright (C) 2006-2013 GRANITE DATA SERVICES S.A.S.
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
package org.granite.config;

import java.io.IOException;
import java.io.InputStream;

import jakarta.servlet.ServletContext;

import org.granite.config.api.Configuration;
import org.granite.config.api.internal.ConfigurationImpl;
import org.granite.config.flex.ServicesConfig;
import org.granite.config.flex.ServletServicesConfig;
import org.xml.sax.SAXException;


public abstract class AbstractFrameworkGraniteConfig {

    ///////////////////////////////////////////////////////////////////////////
    // Static fields.


    private static final String GRANITE_CONFIG_DEFAULT = "/WEB-INF/granite/granite-config.xml";
    private static final String SERVICES_CONFIG_DEFAULT = "/WEB-INF/flex/services-config.xml";

    ///////////////////////////////////////////////////////////////////////////
    // Instance fields.

    private GraniteConfig graniteConfig = null;

    private ServicesConfig servicesConfig = null;

    ///////////////////////////////////////////////////////////////////////////
    // Constructor.

    ///////////////////////////////////////////////////////////////////////////
    // Static GraniteConfig loaders.

    protected void init(ServletContext servletContext, String configPath) throws IOException, SAXException {
        try (InputStream input = resource(servletContext, configuration.getGraniteConfig(), GRANITE_CONFIG_DEFAULT)) {
            graniteConfig = new GraniteConfig(configPath, input, null, null);
        }
        ServletGraniteConfig.loadConfig(servletContext, graniteConfig);

        try (InputStream input = resource(servletContext, configuration.getFlexServicesConfig(), SERVICES_CONFIG_DEFAULT)) {
            servicesConfig = new ServicesConfig(input, null, false);
        }
        ServletServicesConfig.loadConfig(servletContext, servicesConfig);
    }

    // Embedded servlet applications do not need a WAR or an empty WEB-INF directory.
    private static InputStream resource(ServletContext context, String configured, String defaultPath)
            throws IOException {
        InputStream input = context.getResourceAsStream(configured != null ? configured : defaultPath);
        if (input == null && configured != null)
            throw new IOException("Missing explicitly configured GraniteDS resource: " + configured);
        return input;
    }

    public GraniteConfig getGraniteConfig() {
    	return graniteConfig;
    }
    
    public ServicesConfig getServicesConfig() {
    	return servicesConfig;
    }
    
    protected Configuration configuration = new ConfigurationImpl();

    public void setCustomGraniteConfigPath(String path) {
    	configuration.setGraniteConfig(path);
    }

    public void setCustomServicesConfigPath(String path) {
    	configuration.setFlexServicesConfig(path);
    }
}
