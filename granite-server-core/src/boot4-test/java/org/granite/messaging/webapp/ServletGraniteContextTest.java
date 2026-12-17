// SPDX-License-Identifier: LGPL-2.1-or-later
package org.granite.messaging.webapp;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpUpgradeHandler;
import org.granite.context.GraniteContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ServletGraniteContextTest {
    @AfterEach
    void release() {
        GraniteContext.release();
    }

    @Test
    void aSyntheticRequestHasNoTransportAndCannotRotateAnHttpSession() {
        var context = ServletGraniteContext.createThreadInstance(null, null, null, "test", "as3");
        var request = context.getRequest();
        assertSame(request, context.getRequest());
        assertEquals(request.getRequestId(), context.getRequest().getRequestId());
        assertFalse(request.getRequestId().isBlank());
        assertEquals(request.getContentLength(), request.getContentLengthLong());
        assertThrows(IllegalStateException.class, request::changeSessionId);
        assertThrows(ServletException.class, () -> request.upgrade(HttpUpgradeHandler.class));
        assertThrows(UnsupportedOperationException.class, request::getServletConnection);
        assertThrows(UnsupportedOperationException.class, () -> context.getResponse().sendRedirect("/", 302, true));
    }
}
