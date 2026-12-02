# api-gateway

api-gateway is the single entry point of the backend. It receives every request on port 8090, matches the path to one of the routes and forwards it to a live instance found in Eureka. Clients, the Angular app included, never call a business service directly. It is built as in the course workshop "Implémentation API Gateway" (atelier n°6).

## At a glance

| Item | Value |
| --- | --- |
| Owner | Shared (team) |
| Stack | Java 21, Spring Boot 3.5.15, Spring Cloud 2025.0.3: Gateway (WebFlux), Eureka client, LoadBalancer, Actuator, springdoc |
| Port | 8090 (8080 is left to Oracle; the 8085 of the workshop is alert-service here) |
| Database | none |
| Eureka name | `API-GATEWAY` |
| Unified Swagger portal | `http://localhost:8090/swagger-ui.html` |
| Base package | `com.meteo.gateway` |

## Workshop map

| Workshop part | Where it is in this module |
| --- | --- |
| Partie 1: project with the Gateway and Eureka Discovery Client starters, `@EnableDiscoveryClient` | `pom.xml`, `ApiGatewayApplication.java` |
| Partie 2: static configuration (`uri=http://localhost:8081`) | `application-static.properties`, profile `static` |
| Partie 3: dynamic configuration with Eureka (`uri=lb://geo-service`) | `application.properties`, routes 0 to 6 |
| Partie 3, question 2.a: see the routing in the logs | `logging.level...=DEBUG` lines |
| Partie 3, question 2.b: default load-balancing algorithm | Round Robin (see below) |
| Partie 3, question 3: Random for one service only | `config/LoadBalancerConfig.java` + `config/GeoServiceLoadBalancerConfig.java` |
| Partie 4: OpenAPI per service and one Swagger portal at the gateway | springdoc in every service, routes 7 to 13, `springdoc.swagger-ui.urls` |
| Partie 4: Postman | `postman/meteo-app.postman_collection.json` (every request goes through 8090) |

## Partie 1: the project

Dependencies: `spring-cloud-starter-gateway-server-webflux` (the workshop's `spring-cloud-starter-gateway`, renamed in Spring Cloud 2025.0; the old name still works but logs a deprecation warning), `spring-cloud-starter-netflix-eureka-client`, `spring-boot-starter-actuator` and `springdoc-openapi-starter-webflux-ui` (the gateway runs on WebFlux, so it takes the WebFlux flavour of springdoc).

```java
package com.meteo.gateway;

import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableDiscoveryClient   // registers the gateway in Eureka and lets it read the registry
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
```

`@EnableEurekaClient` from the workshop no longer exists in recent Spring Cloud; `@EnableDiscoveryClient` is the one to use.

## Routes

A route is the triplet **id + predicate + uri**. In `application.properties` a list is written with indexes: `routes[0]`, `routes[1]`...

| Route id | Paths | Target |
| --- | --- | --- |
| GEO-SERVICE | `/api/countries/**`, `/api/cities/**` | `lb://geo-service` |
| STATION-SERVICE | `/api/stations/**`, `/api/sensors/**` | `lb://station-service` |
| OBSERVATION-SERVICE | `/api/observations/**`, `/api/air-quality/**` | `lb://observation-service` |
| FORECAST-SERVICE | `/api/forecast-models/**`, `/api/forecasts/**` | `lb://forecast-service` |
| ALERT-SERVICE | `/api/alerts/**`, `/api/notifications/**` | `lb://alert-service` |
| USER-SERVICE | `/api/users/**`, `/api/favorites/**` | `lb://user-service` |
| REPORT-SERVICE | `/api/reports/**`, `/api/report-schedules/**` | `lb://report-service` |
| DOCS-* (7 routes) | `/docs/<service>/v3/api-docs` (`/openapi.json` for Python) | `lb://<service>` with `StripPrefix=2` |

`lb://` means Eureka + load balancing: the gateway asks the registry for the instances of that name and picks one. The path is forwarded as it is: `GET /api/cities/3` on 8090 reaches `GET /api/cities/3` on geo-service.

### Static or dynamic?

| Approach | How to run it | What it gives |
| --- | --- | --- |
| Dynamic, `lb://geo-service` (default) | normal start | uses Eureka; no address written by hand; several instances and load balancing |
| Static, `http://localhost:8081` | VM option `-Dspring.profiles.active=static` | works without Eureka; one fixed address per service; breaks if a port changes |

`application-static.properties`:

```properties
# Configuration STATIQUE (atelier API Gateway, Partie 2 - Methode 2)
# Activer : VM option -Dspring.profiles.active=static  (ou --spring.profiles.active=static)
# La Gateway pointe directement vers l'adresse de chaque microservice : Eureka n'est pas utilise
# pour le routage, mais une seule instance par service est joignable et rien ne bascule si le port change.
spring.cloud.gateway.routes[0].id=GEO-SERVICE
spring.cloud.gateway.routes[0].uri=http://localhost:8081
spring.cloud.gateway.routes[0].predicates[0]=Path=/api/countries/**,/api/cities/**
spring.cloud.gateway.routes[1].id=STATION-SERVICE
spring.cloud.gateway.routes[1].uri=http://localhost:8082
spring.cloud.gateway.routes[1].predicates[0]=Path=/api/stations/**,/api/sensors/**
spring.cloud.gateway.routes[2].id=OBSERVATION-SERVICE
spring.cloud.gateway.routes[2].uri=http://localhost:8083
spring.cloud.gateway.routes[2].predicates[0]=Path=/api/observations/**,/api/air-quality/**
spring.cloud.gateway.routes[3].id=FORECAST-SERVICE
spring.cloud.gateway.routes[3].uri=http://localhost:8084
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/forecast-models/**,/api/forecasts/**
spring.cloud.gateway.routes[4].id=ALERT-SERVICE
spring.cloud.gateway.routes[4].uri=http://localhost:8085
spring.cloud.gateway.routes[4].predicates[0]=Path=/api/alerts/**,/api/notifications/**
spring.cloud.gateway.routes[5].id=USER-SERVICE
spring.cloud.gateway.routes[5].uri=http://localhost:8086
spring.cloud.gateway.routes[5].predicates[0]=Path=/api/users/**,/api/favorites/**
spring.cloud.gateway.routes[6].id=REPORT-SERVICE
spring.cloud.gateway.routes[6].uri=http://localhost:8087
spring.cloud.gateway.routes[6].predicates[0]=Path=/api/reports/**,/api/report-schedules/**
```

## Partie 3: load balancing

**Question 2.a, see the routing.** The two DEBUG lines print, for every request, the route that matched and the address and port of the instance that was called. Start two instances of geo-service (VM option `-Dserver.port=8091` for the second one) and call `GET http://localhost:8090/api/countries` several times.

**Question 2.b, default algorithm.** The calls alternate 8081, 8091, 8081, 8091...: Spring Cloud LoadBalancer uses **Round Robin** by default (`RoundRobinLoadBalancer`). Check it in your own logs for the deliverable.

**Question 3, other algorithms and Random for one service.** Spring Cloud LoadBalancer ships Round Robin (default) and Random; Weighted Response Time and Zone Avoidance come historically from Netflix Ribbon (zone and weighted variants exist as `ServiceInstanceListSupplier` options). Random is applied **only to geo-service**:

```java
package com.meteo.gateway.config;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * Workshop API Gateway, Partie 3 - Question 3.
 * Every service keeps the default strategy (Round Robin) except geo-service, which uses Random.
 * The strategy class is given in "configuration": it must NOT be a @Configuration itself,
 * otherwise Spring would apply Random to every service.
 */
@Configuration
@LoadBalancerClient(name = "geo-service", configuration = GeoServiceLoadBalancerConfig.class)
public class LoadBalancerConfig {
}
```

```java
package com.meteo.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** Random strategy for geo-service only (no @Configuration on purpose, see LoadBalancerConfig). */
public class GeoServiceLoadBalancerConfig {

    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);   // "geo-service"
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}
```

The strategy class must not carry `@Configuration`: if it did, Spring would load it in the main context and Random would apply to every service. Test: with two instances of geo-service the order of 8081 and 8091 becomes irregular, while two instances of another service still alternate.

## Partie 4: one Swagger portal

Every Spring Boot service has `springdoc-openapi-starter-webmvc-ui` (2.8.14, the line built for Spring Boot 3.5; the 2.5.0 of the workshop predates it) and `@Tag`, `@Operation`, `@ApiResponse` on its controllers. Each one serves `/swagger-ui.html` and `/v3/api-docs`; the Python service serves `/docs` and `/openapi.json` (FastAPI).

The gateway gathers them: route `/docs/geo-service/v3/api-docs` goes to geo-service, `StripPrefix=2` removes `/docs/geo-service`, and geo-service answers `/v3/api-docs`. `springdoc.swagger-ui.urls` lists the 7 specs, so `http://localhost:8090/swagger-ui.html` has a drop-down with every service. "Try it out" calls the API through the gateway, because each spec declares `http://localhost:8090` as its first server.

## CORS

The gateway allows requests from `http://localhost:4200` with any method and header. During `npm start` the Angular dev server already forwards `/api` to 8090, so the browser sees one origin.

## Errors

Business errors (400, 404, 409) come from the services and pass through unchanged. The gateway adds its own:

| Status | When |
| --- | --- |
| 404 | no route matches the path, for example `/api/unknown` |
| 503 | the route matches but Eureka has no instance of the target service: it is stopped or still starting |

## Configuration

`src/main/resources/application.properties`:

```properties
# ---------- Service ----------
spring.application.name=api-gateway
# Point d'entree unique ; le port 8080 reste reserve a Oracle (8085 de l'atelier est pris par alert-service)
server.port=8090

# ---------- Eureka ----------
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka/}
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true

# ---------- Routes : configuration dynamique avec Eureka (atelier, Partie 3 - Methode 2) ----------
# Route = id + predicate (Path) + uri ; lb://<nom dans Eureka> = Eureka + load balancing
spring.cloud.gateway.routes[0].id=GEO-SERVICE
spring.cloud.gateway.routes[0].uri=lb://geo-service
spring.cloud.gateway.routes[0].predicates[0]=Path=/api/countries/**,/api/cities/**
spring.cloud.gateway.routes[1].id=STATION-SERVICE
spring.cloud.gateway.routes[1].uri=lb://station-service
spring.cloud.gateway.routes[1].predicates[0]=Path=/api/stations/**,/api/sensors/**
spring.cloud.gateway.routes[2].id=OBSERVATION-SERVICE
spring.cloud.gateway.routes[2].uri=lb://observation-service
spring.cloud.gateway.routes[2].predicates[0]=Path=/api/observations/**,/api/air-quality/**
spring.cloud.gateway.routes[3].id=FORECAST-SERVICE
spring.cloud.gateway.routes[3].uri=lb://forecast-service
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/forecast-models/**,/api/forecasts/**
spring.cloud.gateway.routes[4].id=ALERT-SERVICE
spring.cloud.gateway.routes[4].uri=lb://alert-service
spring.cloud.gateway.routes[4].predicates[0]=Path=/api/alerts/**,/api/notifications/**
spring.cloud.gateway.routes[5].id=USER-SERVICE
spring.cloud.gateway.routes[5].uri=lb://user-service
spring.cloud.gateway.routes[5].predicates[0]=Path=/api/users/**,/api/favorites/**
# 7e microservice, Python (FastAPI), enregistre dans Eureka sous REPORT-SERVICE
spring.cloud.gateway.routes[6].id=REPORT-SERVICE
spring.cloud.gateway.routes[6].uri=lb://report-service
spring.cloud.gateway.routes[6].predicates[0]=Path=/api/reports/**,/api/report-schedules/**

# ---------- Routes de documentation (Partie 4) : /docs/<service>/... -> <service>/... ----------
spring.cloud.gateway.routes[7].id=DOCS-GEO-SERVICE
spring.cloud.gateway.routes[7].uri=lb://geo-service
spring.cloud.gateway.routes[7].predicates[0]=Path=/docs/geo-service/v3/api-docs
spring.cloud.gateway.routes[7].filters[0]=StripPrefix=2
spring.cloud.gateway.routes[8].id=DOCS-STATION-SERVICE
spring.cloud.gateway.routes[8].uri=lb://station-service
spring.cloud.gateway.routes[8].predicates[0]=Path=/docs/station-service/v3/api-docs
spring.cloud.gateway.routes[8].filters[0]=StripPrefix=2
spring.cloud.gateway.routes[9].id=DOCS-OBSERVATION-SERVICE
spring.cloud.gateway.routes[9].uri=lb://observation-service
spring.cloud.gateway.routes[9].predicates[0]=Path=/docs/observation-service/v3/api-docs
spring.cloud.gateway.routes[9].filters[0]=StripPrefix=2
spring.cloud.gateway.routes[10].id=DOCS-FORECAST-SERVICE
spring.cloud.gateway.routes[10].uri=lb://forecast-service
spring.cloud.gateway.routes[10].predicates[0]=Path=/docs/forecast-service/v3/api-docs
spring.cloud.gateway.routes[10].filters[0]=StripPrefix=2
spring.cloud.gateway.routes[11].id=DOCS-ALERT-SERVICE
spring.cloud.gateway.routes[11].uri=lb://alert-service
spring.cloud.gateway.routes[11].predicates[0]=Path=/docs/alert-service/v3/api-docs
spring.cloud.gateway.routes[11].filters[0]=StripPrefix=2
spring.cloud.gateway.routes[12].id=DOCS-USER-SERVICE
spring.cloud.gateway.routes[12].uri=lb://user-service
spring.cloud.gateway.routes[12].predicates[0]=Path=/docs/user-service/v3/api-docs
spring.cloud.gateway.routes[12].filters[0]=StripPrefix=2
spring.cloud.gateway.routes[13].id=DOCS-REPORT-SERVICE
spring.cloud.gateway.routes[13].uri=lb://report-service
spring.cloud.gateway.routes[13].predicates[0]=Path=/docs/report-service/openapi.json
spring.cloud.gateway.routes[13].filters[0]=StripPrefix=2

# ---------- CORS : autoriser le frontend Angular (npm start) ----------
spring.cloud.gateway.globalcors.cors-configurations.[/**].allowed-origins=http://localhost:4200
spring.cloud.gateway.globalcors.cors-configurations.[/**].allowed-methods=*
spring.cloud.gateway.globalcors.cors-configurations.[/**].allowed-headers=*

# ---------- Visualiser le routage (Partie 3 - question 2.a) ----------
# A chaque requete, la console montre la route choisie et l'instance appelee (adresse:port)
logging.level.org.springframework.cloud.gateway=DEBUG
logging.level.reactor.netty.http.client=DEBUG

# ---------- Portail Swagger unifie (Partie 4) : http://localhost:8090/swagger-ui.html ----------
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.swagger-ui.urls[0].name=geo-service
springdoc.swagger-ui.urls[0].url=/docs/geo-service/v3/api-docs
springdoc.swagger-ui.urls[1].name=station-service
springdoc.swagger-ui.urls[1].url=/docs/station-service/v3/api-docs
springdoc.swagger-ui.urls[2].name=observation-service
springdoc.swagger-ui.urls[2].url=/docs/observation-service/v3/api-docs
springdoc.swagger-ui.urls[3].name=forecast-service
springdoc.swagger-ui.urls[3].url=/docs/forecast-service/v3/api-docs
springdoc.swagger-ui.urls[4].name=alert-service
springdoc.swagger-ui.urls[4].url=/docs/alert-service/v3/api-docs
springdoc.swagger-ui.urls[5].name=user-service
springdoc.swagger-ui.urls[5].url=/docs/user-service/v3/api-docs
springdoc.swagger-ui.urls[6].name=report-service
springdoc.swagger-ui.urls[6].url=/docs/report-service/openapi.json

# ---------- Actuator (observabilite) ----------
# Endpoints exposes sous /actuator (seul health l'est par defaut)
management.endpoints.web.exposure.include=health,info,metrics,loggers,gateway
# Detail des composants dans /actuator/health (db, diskSpace, ping...)
management.endpoint.health.show-details=always
# Transmettre a Eureka le statut de /actuator/health (le service passe DOWN si sa base tombe)
eureka.client.healthcheck.enabled=true
# Publier les proprietes info.* dans /actuator/info
management.info.env.enabled=true

# Contenu affiche par /actuator/info (lien de l'instance dans le dashboard Eureka)
info.app.name=api-gateway
info.app.version=1.0.0
info.app.description=Point d'entree unique de l'application meteo
info.app.team=Equipe
```

## Monitoring

- `http://localhost:8090/actuator/health` returns `"status": "UP"` with its components.
- `http://localhost:8090/actuator/gateway/routes` lists the routes the gateway has loaded.
- `http://localhost:8090/actuator/info` and `/actuator/metrics` as in every service.

## Code structure

```
api-gateway/
├── src/main/java/com/meteo/gateway/
│   ├── config/
│   │   ├── GeoServiceLoadBalancerConfig.java   Random strategy (question 3)
│   │   └── LoadBalancerConfig.java             applies it to geo-service only
│   └── ApiGatewayApplication.java
├── src/main/resources/
│   ├── application.properties                  dynamic routes (lb://), logs, Swagger, Actuator
│   └── application-static.properties           static routes (profile "static")
└── pom.xml
```

## Run and test

1. Start the Eureka server and the services. Start the gateway last, so the services are already registered.
2. Run `ApiGatewayApplication` from IntelliJ, or `mvn -pl api-gateway spring-boot:run`.
3. `GET http://localhost:8090/api/countries` gives the same answer as `GET http://localhost:8081/api/countries`.
4. Open `http://localhost:8090/swagger-ui.html` and pick a service in the drop-down (screenshot for Partie 4).
5. Second instance of geo-service on 8091, then call `/api/countries` several times and read the gateway logs (questions 2.b and 3).
6. Stop geo-service and call again: once Eureka has removed it, the gateway answers 503.
