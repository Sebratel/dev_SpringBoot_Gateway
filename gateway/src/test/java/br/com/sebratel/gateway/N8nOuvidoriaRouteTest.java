package br.com.sebratel.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rota do painel da Ouvidoria: /api/v1/ouvidoria/{relatorio,saidas,config} vira o webhook
 * /webhook/ouvidoria-painel-{...} do n8n, com o token do webhook acrescentado pelo gateway.
 */
@SpringBootTest
class N8nOuvidoriaRouteTest {

    @Autowired
    private RouteDefinitionLocator routeLocator;

    private RouteDefinition route() {
        return routeLocator.getRouteDefinitions().collectList().block().stream()
                .filter(route -> "n8n-ouvidoria-painel".equals(route.getId()))
                .findFirst().orElse(null);
    }

    @Test
    void exposesOnlyTheThreePainelEndpoints() {
        RouteDefinition route = route();
        assertNotNull(route, "rota n8n-ouvidoria-painel ausente");
        Set<String> paths = new TreeSet<>();
        route.getPredicates().stream().filter(predicate -> "Path".equals(predicate.getName()))
                .forEach(predicate -> paths.addAll(predicate.getArgs().values()));
        assertEquals(Set.of("/api/v1/ouvidoria/relatorio", "/api/v1/ouvidoria/saidas", "/api/v1/ouvidoria/config"), paths);
    }

    @Test
    void rewritesToTheN8nWebhookAndAddsTheToken() {
        RouteDefinition route = route();
        assertNotNull(route);
        assertEquals("https", route.getUri().getScheme());
        assertTrue(route.getUri().getHost().startsWith("n8n"), route.getUri().toString());

        FilterDefinition rewrite = route.getFilters().stream()
                .filter(filter -> "RewritePath".equals(filter.getName())).findFirst().orElseThrow();
        // "$\\{segmento}" e a forma escrita no YAML: o gateway a troca pelo grupo capturado
        assertEquals("/webhook/ouvidoria-painel-$\\{segmento}", rewrite.getArgs().get("_genkey_1"));

        FilterDefinition header = route.getFilters().stream()
                .filter(filter -> "SetRequestHeader".equals(filter.getName())).findFirst().orElseThrow();
        assertEquals("x-painel-token", header.getArgs().get("_genkey_0"));
    }
}
