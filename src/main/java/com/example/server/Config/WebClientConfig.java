package com.example.server.Config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient supabaseWebClient(@Value("${supabase.url}") String supabaseUrl,
                                       @Value("${supabase.anon.key}") String anonKey) {
        return WebClient.builder()
                .baseUrl(supabaseUrl)
                .defaultHeader("apikey", anonKey) // For anon usage
                .defaultHeader("Authorization", "Bearer " + anonKey)
                .build();
    }

    @Bean
    public WebClient supabaseServiceClient(@Value("${supabase.url}") String supabaseUrl,
                                           @Value("${supabase.service-key}") String serviceKey) {
        return WebClient.builder()
                .baseUrl(supabaseUrl)
                .defaultHeader("apikey", serviceKey) // For admin/service usage
                .defaultHeader("Authorization", "Bearer " + serviceKey)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Bean
    public WebClient webClient(WebClient.Builder builder) {
        return builder
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create().responseTimeout(Duration.ofSeconds(20))
                ))
                .build();
    }

}

