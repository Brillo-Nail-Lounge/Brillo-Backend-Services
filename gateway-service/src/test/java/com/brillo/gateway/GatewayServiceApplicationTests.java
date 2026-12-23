package com.brillo.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayServiceApplicationTests {

    @Autowired
    private RouteDefinitionLocator routeDefinitionLocator;

    @Test
    void routesCustomerAndStaffApisToTheirServices() {
        List<RouteDefinition> definitions = routeDefinitionLocator
                .getRouteDefinitions()
                .collectList()
                .block();

        Map<String, RouteDefinition> routes = definitions.stream()
                .collect(Collectors.toMap(RouteDefinition::getId, Function.identity()));

        assertEquals(5, routes.size());
        assertTrue(routes.containsKey("auth-service"));
        assertTrue(routes.containsKey("catalog-service"));
        assertTrue(routes.containsKey("booking-service"));
        assertTrue(routes.containsKey("testimonial-service"));
        assertTrue(routes.containsKey("staff-service"));

        assertEquals("http://localhost:8081", routes.get("auth-service").getUri().toString());
        assertEquals("http://localhost:8082", routes.get("catalog-service").getUri().toString());
        assertEquals("http://localhost:8083", routes.get("booking-service").getUri().toString());
        assertEquals("http://localhost:8084", routes.get("testimonial-service").getUri().toString());
        assertEquals("http://localhost:8085", routes.get("staff-service").getUri().toString());
    }
}
