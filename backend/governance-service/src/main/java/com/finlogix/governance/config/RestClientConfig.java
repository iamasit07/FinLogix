package com.finlogix.governance.config;

import com.finlogix.common.security.InternalServiceAuthInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configures {@link RestClient} instances for outbound {@code /internal/v1/**}
 * HTTP calls with the {@code X-Internal-Service-Key} header.
 */
@Configuration
public class RestClientConfig {

    private final String internalServiceKey;

    public RestClientConfig(
            @Value("${finlogix.internal.service-key:finlogix-internal-dev-key-2026}") String internalServiceKey) {
        this.internalServiceKey = internalServiceKey;
    }

    @Bean
    public RestClient authPolicyRestClient(RestClient.Builder builder,
            @Value("${finlogix.services.auth-policy-url:http://127.0.0.1:8021}") String baseUrl) {
        return buildInternalClient(builder, baseUrl);
    }

    @Bean
    public RestClient inventoryRestClient(RestClient.Builder builder,
            @Value("${finlogix.services.inventory-url:http://127.0.0.1:8022}") String baseUrl) {
        return buildInternalClient(builder, baseUrl);
    }

    @Bean
    public RestClient procurementRestClient(RestClient.Builder builder,
            @Value("${finlogix.services.procurement-url:http://127.0.0.1:8023}") String baseUrl) {
        return buildInternalClient(builder, baseUrl);
    }

    @Bean
    public RestClient salesRestClient(RestClient.Builder builder,
            @Value("${finlogix.services.sales-url:http://127.0.0.1:8024}") String baseUrl) {
        return buildInternalClient(builder, baseUrl);
    }

    private RestClient buildInternalClient(RestClient.Builder builder, String baseUrl) {
        return builder.clone()
                .requestFactory(new JdkClientHttpRequestFactory())
                .baseUrl(baseUrl)
                .defaultHeader(InternalServiceAuthInterceptor.HEADER_NAME, internalServiceKey)
                .build();
    }
}
