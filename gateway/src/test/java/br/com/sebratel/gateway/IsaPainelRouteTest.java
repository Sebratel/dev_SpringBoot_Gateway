package br.com.sebratel.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rota do Painel da ISA Comercial: /api/v1/isa/** vai ao backend do painel (rede gateway-backend), com circuit breaker
 * proprio e retry so de GET. Fica fora do manifesto do BFF (id "ms-", nao "svc-").
 */
@SpringBootTest
class IsaPainelRouteTest {

    @Autowired
    private RouteDefinitionLocator routeLocator;

    private RouteDefinition route() {
        return routeLocator.getRouteDefinitions().collectList().block().stream()
                .filter(route -> "ms-isa-painel".equals(route.getId()))
                .findFirst().orElse(null);
    }

    @Test
    void routesOnlyTheIsaNamespaceToThePainelBackend() {
        RouteDefinition route = route();
        assertNotNull(route, "rota ms-isa-painel ausente");
        assertEquals("isa-painel-backend", route.getUri().getHost());
        assertEquals(3000, route.getUri().getPort());
        String path = route.getPredicates().stream().filter(p -> "Path".equals(p.getName()))
                .flatMap(p -> p.getArgs().values().stream()).findFirst().orElseThrow();
        assertEquals("/api/v1/isa/**", path);
    }

    @Test
    void hasItsOwnCircuitBreakerAndRetriesOnlyGet() {
        RouteDefinition route = route();
        assertNotNull(route);
        Map<String, String> breaker = route.getFilters().stream().filter(f -> "CircuitBreaker".equals(f.getName()))
                .findFirst().orElseThrow().getArgs();
        assertEquals("isapainel", breaker.get("name"));
        assertEquals("forward:/fallback/isapainel", breaker.get("fallbackUri"));
        Map<String, String> retry = route.getFilters().stream().filter(f -> "Retry".equals(f.getName()))
                .findFirst().orElseThrow().getArgs();
        assertEquals("GET", retry.get("methods"));
        assertTrue(route.getOrder() >= 0);
    }
}
