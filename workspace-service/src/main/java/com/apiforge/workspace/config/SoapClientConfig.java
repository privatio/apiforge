package com.apiforge.workspace.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;

import java.time.Duration;

@Configuration
public class SoapClientConfig {

    @Bean
    public Jaxb2Marshaller reportMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath("com.apiforge.workspace.soap.generated");
        return marshaller;
    }

    @Bean
    public WebServiceTemplate reportWebServiceTemplate(
            Jaxb2Marshaller reportMarshaller,
            @Value("${workspace.report.url}") String url,
            @Value("${workspace.report.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${workspace.report.read-timeout-ms}") long readTimeoutMs) {

        HttpUrlConnectionMessageSender sender = new HttpUrlConnectionMessageSender();
        sender.setConnectionTimeout(Duration.ofMillis(connectTimeoutMs)); // explicit SOAP timeouts
        sender.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        WebServiceTemplate template = new WebServiceTemplate(reportMarshaller);
        template.setDefaultUri(url);
        template.setMessageSender(sender);
        return template;
    }
}
