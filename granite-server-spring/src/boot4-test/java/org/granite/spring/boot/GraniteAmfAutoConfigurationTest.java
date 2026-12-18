// SPDX-License-Identifier: LGPL-2.1-or-later
package org.granite.spring.boot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.Principal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import flex.messaging.messages.AcknowledgeMessage;
import flex.messaging.messages.CommandMessage;
import flex.messaging.messages.ErrorMessage;
import flex.messaging.messages.Message;
import flex.messaging.messages.RemotingMessage;
import org.granite.context.GraniteContext;
import org.granite.context.SimpleGraniteContext;
import org.granite.messaging.amf.AMF0Body;
import org.granite.messaging.amf.AMF0Message;
import org.granite.messaging.amf.AMF3Object;
import org.granite.messaging.amf.io.AMF0Deserializer;
import org.granite.messaging.amf.io.AMF0Serializer;
import org.granite.messaging.service.security.AbstractSecurityContext;
import org.granite.messaging.service.security.AbstractSecurityService;
import org.granite.messaging.service.security.SecurityService;
import org.granite.messaging.service.security.SecurityServiceException;
import org.granite.spring.ServerFilter;
import org.granite.spring.SpringGraniteConfig;
import org.granite.tide.annotations.TideEnabled;
import org.granite.tide.invocation.InvocationCall;
import org.granite.tide.invocation.InvocationResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.junit.jupiter.api.Assertions.*;

class GraniteAmfAutoConfigurationTest {
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class App {}

    @TideEnabled
    public static class Echo {
        public String echo(String value) { return "ok:" + value; }
        public String forbidden(String value) { throw new AssertionError("unexpected invocation"); }
    }

    @Configuration(proxyBeanMethods = false)
    static class Demo {
        @Bean Echo echoService() { return new Echo(); }

        @Bean SecurityService policy() {
            return new AbstractSecurityService() {
                public void configure(Map<String, String> settings) {}
                public Principal login(Object credentials, String charset) {
                    throw SecurityServiceException.newInvalidCredentialsException();
                }
                public void logout() {}
                public Object authorize(AbstractSecurityContext context) throws Exception {
                    if (context.getMessage() instanceof RemotingMessage message
                            && "server".equals(message.getDestination())
                            && "invokeComponent".equals(message.getOperation())
                            && message.getBody() instanceof Object[] args && args.length == 5
                            && "echoService".equals(args[0]) && args[1] == null && "echo".equals(args[2]))
                        return context.invoke();
                    throw SecurityServiceException.newAccessDeniedException();
                }
            };
        }
    }

    private static final String ENABLED = "--graniteds.amf.enabled=true";
    private static ConfigurableApplicationContext app;
    private static HttpClient client;
    private static URI endpoint;

    private static SpringApplicationBuilder application() {
        return new SpringApplicationBuilder(App.class)
                .properties("server.address=127.0.0.1", "server.port=0", "server.servlet.context-path=/sample",
                        "spring.main.banner-mode=off", "logging.level.root=OFF")
                .registerShutdownHook(false);
    }

    @BeforeAll
    static void start() {
        app = application().sources(Demo.class).run(ENABLED);
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        endpoint = URI.create("http://127.0.0.1:" + app.getEnvironment().getRequiredProperty("local.server.port")
                + "/sample/graniteamf/amf.txt");
    }

    @AfterAll
    static void stop() {
        if (client != null) client.close();
        if (app != null) app.close();
    }

    @Test
    void noEndpointByDefault() {
        try (var disabled = application().run()) {
            assertTrue(disabled.getBeansOfType(ServerFilter.class).isEmpty());
        }
    }

    @Test
    void requiresAnExplicitSecurityService() {
        var error = assertThrows(Exception.class, () -> {
            try (var ignored = application().run(ENABLED)) {
                fail("startup must fail without an authorization policy");
            }
        });
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        assertInstanceOf(NoSuchBeanDefinitionException.class, cause);
        assertTrue(cause.getMessage().contains(SecurityService.class.getName()));
    }

    @Test
    void limitsSerializedTypesToTheProtocolByDefault() {
        var rules = app.getBean(SpringGraniteConfig.class).getGraniteConfig().getAmf3DeserializerSecurizer();
        assertTrue(rules.allowInstantiation(InvocationCall.class.getName()));
        assertFalse(rules.allowInstantiation(Echo.class.getName()));
        assertFalse(rules.allowInstantiation("example.Customer"));
    }

    @Test
    void rejectsOtherHttpMethodsAndMediaTypes() throws Exception {
        var get = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(5)).GET().build();
        assertEquals(405, client.send(get, HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(415, post(new byte[0], "text/plain").statusCode());
    }

    @Test
    void handshakeAndTideUseRealEmbeddedTomcatWithoutSeam() throws Exception {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("org.jboss.seam.Component"));
        var ping = new CommandMessage();
        ping.setOperation(CommandMessage.CLIENT_PING_OPERATION);
        assertFalse(send(ping) instanceof ErrorMessage);
        var result = assertInstanceOf(InvocationResult.class, send(call("echo")).getBody());
        assertEquals("ok:écho", result.getResult());
    }

    @Test
    void acceptsTideRequestsFromThePreviousCodec() throws Exception {
        // The 3.0.2.GA-boot4-r1 writer put parameters before operation. Re-encoding
        // call("echo") with the current writer would hide that difference.
        byte[] request = Base64.getMimeDecoder().decode("""
            AAMAAAABAARudWxsAAIvMf////8KAAAAAREKgVNPZmxleC5tZXNzYWdpbmcubWVzc2FnZXMuUmVt
            b3RpbmdNZXNzYWdlF2Rlc3RpbmF0aW9uDXNvdXJjZQlib2R5FXRpbWVUb0xpdmUbY29ycmVsYXRp
            b25JZBN0aW1lc3RhbXAPaGVhZGVycxFjbGllbnRJZBNtZXNzYWdlSWQdcmVtb3RlUGFzc3dvcmQd
            cmVtb3RlVXNlcm5hbWUVcGFyYW1ldGVycxNvcGVyYXRpb24GDXNlcnZlcgEJCwEGF2VjaG9TZXJ2
            aWNlAQYJZWNobwkDAQYLw6ljaG8KM1VvcmcuZ3Jhbml0ZS50aWRlLmludm9jYXRpb24uSW52b2Nh
            dGlvbkNhbGwTbGlzdGVuZXJzD3VwZGF0ZXMPcmVzdWx0cwoHQ2ZsZXgubWVzc2FnaW5nLmlvLkFy
            cmF5Q29sbGVjdGlvbgkBAQoJCQEBCQEBBQAAAAAAAAAAAQVCcfcfsEUAAAoLAQlEU0lkBgduaWwB
            AQZJNWE0ZGE1MjktY2QyZi00OGI5LThhYmQtNDE0NDU4MzBkZjJmAQEBBh9pbnZva2VDb21wb25l
            bnQ=
            """);
        var config = app.getBean(SpringGraniteConfig.class);
        SimpleGraniteContext.createThreadInstance(config.getGraniteConfig(), config.getServicesConfig(), new HashMap<>());
        try {
            var ack = exchange(request, "5a4da529-cd2f-48b9-8abd-41445830df2f");
            assertEquals("ok:écho", assertInstanceOf(InvocationResult.class, ack.getBody()).getResult());
        }
        finally {
            GraniteContext.release();
        }
    }

    @Test
    void deniedOperationReturnsAmfFault() throws Exception {
        var error = assertInstanceOf(ErrorMessage.class, send(call("forbidden")));
        assertTrue(error.getFaultCode().endsWith("AccessDenied"));
    }

    @Test
    void customPathReplacesTheDefaultMapping() throws Exception {
        try (var custom = application().sources(Demo.class).run(ENABLED, "--graniteds.amf.path=/api/remoting")) {
            String base = "http://127.0.0.1:" + custom.getEnvironment().getRequiredProperty("local.server.port");
            for (String path : new String[]{"/sample/api/remoting", "/sample/graniteamf/amf.txt"}) {
                var request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(5)).GET().build();
                assertEquals(path.endsWith("remoting") ? 405 : 404,
                        client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
            }
        }
    }

    private static RemotingMessage call(String method) {
        var call = new InvocationCall();
        call.setListeners(new ArrayList<>());
        call.setUpdates(new ArrayList<>());
        call.setResults(new Object[0]);
        var message = new RemotingMessage();
        message.setDestination("server");
        message.setOperation("invokeComponent");
        message.setBody(new Object[]{"echoService", null, method, new Object[]{"écho"}, call});
        return message;
    }

    private static HttpResponse<byte[]> post(byte[] data, String contentType) throws Exception {
        var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(5))
                .header("Content-Type", contentType).POST(HttpRequest.BodyPublishers.ofByteArray(data)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private static AcknowledgeMessage send(Message message) throws Exception {
        var config = app.getBean(SpringGraniteConfig.class);
        SimpleGraniteContext.createThreadInstance(config.getGraniteConfig(), config.getServicesConfig(), new HashMap<>());
        try {
            message.setMessageId(UUID.randomUUID().toString());
            message.setHeader("DSId", "nil");
            var request = new AMF0Message();
            request.setVersion(3);
            request.addBody("null", "/1", new Object[]{new AMF3Object(message)}, AMF0Body.DATA_TYPE_ARRAY);
            var out = new ByteArrayOutputStream();
            new AMF0Serializer(out).serializeMessage(request);
            return exchange(out.toByteArray(), message.getMessageId());
        }
        finally {
            GraniteContext.release();
        }
    }

    private static AcknowledgeMessage exchange(byte[] request, String messageId) throws Exception {
        var response = post(request, "application/x-amf");
        assertEquals(200, response.statusCode());
        var packet = new AMF0Deserializer(new ByteArrayInputStream(response.body())).getAMFMessage();
        var body = packet.getBody(0).getValue();
        var ack = assertInstanceOf(AcknowledgeMessage.class, body instanceof AMF3Object amf ? amf.getValue() : body);
        assertEquals(messageId, ack.getCorrelationId());
        return ack;
    }
}
