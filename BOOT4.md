# GraniteDS AMF on Spring Boot 4

This branch ports the server-side AMF and Tide component path from
[GraniteDS 3.0.2.GA](https://github.com/graniteds/graniteds/tree/6f756c172ee3f7b9ea448651883c809ca1ac8604).
It builds from source on JDK 21. The tested stack uses Spring Boot 4.2.0,
Spring Framework 7.1 and embedded Tomcat 11 with Jakarta Servlet 6.1.

## Build and consume

Run `mvn clean verify` at the root to run the port's tests. Run `mvn install`
to use the artifacts from your local Maven repository. The Maven build
selects the server core, Jakarta Bean Validation and Spring integration.
The other Gradle projects and their historical test suites are outside this port.

Use the following dependency in a Boot Web MVC application with
`spring-boot-starter-webmvc` and an embedded servlet container.

```xml
<dependency>
    <groupId>com.github.heyoulin.graniteds</groupId>
    <artifactId>granite-server-spring-boot4</artifactId>
    <version>3.0.2.GA-boot4-r1</version>
</dependency>
```

Keep the original 3.x server JARs off the application's classpath. The Java
package names and AMF type aliases are intentionally preserved. The two builds
would otherwise provide duplicate classes.

## Enable the endpoint

Adding the dependency leaves the endpoint disabled. Register an
`org.granite.messaging.service.security.SecurityService` bean that authenticates
users and authorizes destinations, component names and operations. Deny unknown
calls. Enable the endpoint only after defining that policy.

```properties
graniteds.amf.enabled=true
graniteds.amf.path=/graniteamf/amf.txt
graniteds.amf.destination=server
```

The path is relative to the servlet context. The endpoint accepts POST with
`application/x-amf`. The application owns HTTP security, CSRF protection, session
lifecycle and identity mapping. Keep the endpoint behind those controls.
Existing Spring XML server filters take precedence over the auto-configuration.

Expose Spring beans with `@TideEnabled` and preserve their wire names.
The built-in AMF3 type policy permits the protocol envelope and Tide invocation
types. To accept application DTOs, supply an `AMF3DeserializerSecurizer` bean
that permits the required protocol types and a finite set of reviewed DTOs.
A custom bean replaces the built-in policy. Keep the list narrow. The Spring
configuration also accepts an optional `AMF3MessageInterceptor` for
application-specific context updates.

See [the embedded HTTP test](granite-server-spring/src/boot4-test/java/org/granite/spring/boot/GraniteAmfAutoConfigurationTest.java)
for a synthetic service, a restricted test policy and AMF request construction.
The sample policy only permits a single demo operation and does not implement login.

## Scope

This port targets servlet-based Tide remoting to Spring beans. It does not
implement Seam conversation state, a legacy identity provider, controller
dispatch through the removed Spring MVC annotation adapter, Spring Security 3,
Hibernate 3/4, JDO, Spring Data paging or container-specific adapters.
Applications must validate their own authorization, persistence, serialization,
messaging and client interoperability before rollout. The Flex projects are
unchanged. See the license in each server module.
