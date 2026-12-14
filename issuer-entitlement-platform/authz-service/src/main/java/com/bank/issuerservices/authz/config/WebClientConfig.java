package com.bank.issuerservices.authz.config;

import io.netty.channel.ChannelOption;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

/**
 * Reactive WebClient beans for non-blocking HTTP communication with EEMS and OPA.
 */
@Configuration
public class WebClientConfig {

    @Bean
    public WebClient eemsWebClient(WebClient.Builder builder, EntitlementProperties properties) {
        return buildClient(builder, properties.eems().baseUrl(), properties.eems().timeoutMs());
    }

    @Bean
    public WebClient opaWebClient(WebClient.Builder builder, EntitlementProperties properties) {
        return buildClient(builder, properties.opa().baseUrl(), properties.opa().timeoutMs());
    }

    private WebClient buildClient(WebClient.Builder builder, String baseUrl, int timeoutMs) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, timeoutMs)
                .responseTimeout(Duration.ofMillis(timeoutMs));
        return builder
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }
}
