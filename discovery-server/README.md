# discovery-server

discovery-server is the service registry (Netflix Eureka). Every service registers its name and address at startup and renews it every 30 seconds; the gateway asks the registry where to send each request. It must start first.

## At a glance

| Item | Value |
| --- | --- |
| Owner | Shared (team) |
| Stack | Java 21, Spring Boot 3.5.15, Spring Cloud 2025.0.3, Netflix Eureka Server |
| Port | 8761 |
| Database | none: the registry lives in memory and is rebuilt as services register |
| Dashboard | `http://localhost:8761` |
| Name (`spring.application.name`) | `eureka` |
| Main class | `EurekaApplication` (`@EnableEurekaServer`) |
| Base package | `com.meteo.discovery` |

## What registers

Eight applications appear on the dashboard when everything runs. The registry does not register itself.

| Name on the dashboard | Service | Port | Registered by |
| --- | --- | --- | --- |
| `GEO-SERVICE` | geo-service | 8081 | Spring Eureka client |
| `STATION-SERVICE` | station-service | 8082 | Spring Eureka client |
| `OBSERVATION-SERVICE` | observation-service | 8083 | Spring Eureka client |
| `FORECAST-SERVICE` | forecast-service | 8084 | Spring Eureka client |
| `ALERT-SERVICE` | alert-service | 8085 | Spring Eureka client |
| `USER-SERVICE` | user-service | 8086 | Spring Eureka client |
| `REPORT-SERVICE` | report-service | 8087 | py-eureka-client (Python) |
| `API-GATEWAY` | api-gateway | 8090 | Spring Eureka client |

## How registration works

1. At startup, each service sends its name, host, port and health URL to `http://localhost:8761/eureka/`.
2. Every 30 seconds it renews its lease (heartbeat).
3. An instance that stops renewing is removed after its lease expires (90 seconds by default).
4. The gateway keeps a copy of the registry and refreshes it every 30 seconds, so a new service can take up to a minute to be reachable through 8090.

## Configuration

Built exactly as in the course workshop (Partie 1): the dependency `spring-cloud-starter-netflix-eureka-server`, the
annotation `@EnableEurekaServer` on the main class, and `src/main/resources/application.properties`:

```properties
spring.application.name=eureka
server.port=8761
# Le serveur ne s'enregistre pas lui-meme et ne met pas le registre en cache
eureka.client.register-with-eureka=false
eureka.client.fetch-registry=false

# Developpement uniquement (chapitre 4) : desactive l'auto-preservation
# pour que les services arretes disparaissent vite du dashboard. En production : supprimer cette ligne.
eureka.server.enable-self-preservation=false
```

| Property | Why |
| --- | --- |
| `spring.application.name=eureka` | a unique name for the application |
| `server.port=8761` | the usual port of a Eureka server |
| `eureka.client.register-with-eureka=false` | the server does not register itself |
| `eureka.client.fetch-registry=false` | the server does not keep a local copy of the client list |
| `eureka.server.enable-self-preservation=false` | development only (chapter 4): stopped services disappear quickly; remove it in production |

Every client points to it with `eureka.client.service-url.defaultZone=http://localhost:8761/eureka`.

## The main class

```java
package com.meteo.discovery;

import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableEurekaServer   // the application behaves as a Eureka server
@SpringBootApplication
public class EurekaApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaApplication.class, args);
    }
}
```

## Useful URLs

| URL | What you see |
| --- | --- |
| `http://localhost:8761` | the dashboard: "Instances currently registered", one line per name, status UP / DOWN |
| `http://localhost:8761/eureka/apps` | the whole registry as XML (add `Accept: application/json` for JSON) |
| `http://localhost:8761/eureka/apps/REPORT-SERVICE` | one application, with its `healthCheckUrl` and `statusPageUrl` |

## Health in the registry

With Actuator and `eureka.client.healthcheck.enabled=true`, each Spring Boot service sends its real health, not just its
heartbeat. If geo-service loses PostgreSQL, `/actuator/health` turns DOWN and `GEO-SERVICE` shows DOWN on the
dashboard; the gateway stops sending it requests. The link of each instance on the dashboard opens `/actuator/info`
(`/info` for the Python service).

## Troubleshooting

- A service is missing from the dashboard: check `eureka.client.service-url.defaultZone` (or `EUREKA_URL`) in its `application.properties`, then its logs; clients retry on their own once the registry is up.
- The dashboard shows a red warning that self-preservation is turned off: expected with this development setting.
- The gateway answers 503 right after a service starts: wait for the registration and the gateway's next refresh, up to about a minute.

## Code structure

The whole server is one annotated class, `@EnableEurekaServer`, plus its configuration.

```
discovery-server/
├── src/
│   └── main/
│       ├── java/com/meteo/discovery/
│       │   └── EurekaApplication.java
│       └── resources/
│           └── application.properties
└── pom.xml
```

## Run and test

1. Run `EurekaApplication` from IntelliJ, or `mvn -pl discovery-server spring-boot:run` from the project root, before any other service.
2. Open `http://localhost:8761`: the "Instances currently registered" list is empty at first.
3. Start the other services; each name appears with its status UP within about 30 seconds.
4. Start a second instance of a service (VM option `-Dserver.port=8091` for geo-service): the line `GEO-SERVICE` shows two instances.
