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
