package com.apiforge.report.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.test.server.ResponseMatcher;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

import javax.xml.transform.Source;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.payload;

/** Integration test of the SOAP contract using MockWebServiceClient. */
@SpringBootTest
@ActiveProfiles("test")
class ReportEndpointIT {

    private static final String NS = "http://apiforge.com/report";

    @Autowired
    ApplicationContext context;

    MockWebServiceClient client;

    @BeforeEach
    void setUp() throws Exception {
        client = MockWebServiceClient.createClient(context);
    }

    /** Matches any SOAP response whose body carries a Fault. */
    private static ResponseMatcher soapFault() {
        return (WebServiceMessage request, WebServiceMessage response) -> {
            if (!(response instanceof SoapMessage soap) || !soap.getSoapBody().hasFault()) {
                throw new AssertionError("Expected a SOAP Fault but got a normal response");
            }
        };
    }

    private Source submitRequest(String execId, int total, int ok, int ko) {
        return new StringSource(
                "<ns:SubmitReportRequest xmlns:ns=\"" + NS + "\"><ns:report>"
                        + "<ns:executionId>" + execId + "</ns:executionId>"
                        + "<ns:campaignName>Smoke</ns:campaignName>"
                        + "<ns:totalRequests>" + total + "</ns:totalRequests>"
                        + "<ns:successCount>" + ok + "</ns:successCount>"
                        + "<ns:failureCount>" + ko + "</ns:failureCount>"
                        + "<ns:totalDurationMs>500</ns:totalDurationMs>"
                        + "<ns:status>COMPLETED</ns:status>"
                        + "</ns:report></ns:SubmitReportRequest>");
    }

    @Test
    void submitThenGet_roundTrip() throws Exception {
        client.sendRequest(withPayload(submitRequest("it-1", 3, 2, 1)))
                .andExpect(payload(new StringSource(
                        "<ns:SubmitReportResponse xmlns:ns=\"" + NS + "\">"
                                + "<ns:executionId>it-1</ns:executionId>"
                                + "<ns:archived>true</ns:archived>"
                                + "</ns:SubmitReportResponse>")));

        client.sendRequest(withPayload(new StringSource(
                        "<ns:GetReportRequest xmlns:ns=\"" + NS + "\">"
                                + "<ns:executionId>it-1</ns:executionId></ns:GetReportRequest>")))
                .andExpect(org.springframework.ws.test.server.ResponseMatchers.xpath(
                        "/ns:GetReportResponse/ns:report/ns:campaignName", java.util.Map.of("ns", NS))
                        .evaluatesTo("Smoke"));
    }

    @Test
    void submit_duplicate_returnsDuplicateReportFault() {
        client.sendRequest(withPayload(submitRequest("it-dup", 1, 1, 0)));
        client.sendRequest(withPayload(submitRequest("it-dup", 1, 1, 0)))
                .andExpect(soapFault());
    }

    @Test
    void submit_invalidCounts_returnsFault() {
        client.sendRequest(withPayload(submitRequest("it-bad", 5, 1, 1)))
                .andExpect(soapFault());
    }

    @Test
    void get_unknownExecution_returnsFault() {
        client.sendRequest(withPayload(new StringSource(
                        "<ns:GetReportRequest xmlns:ns=\"" + NS + "\">"
                                + "<ns:executionId>missing</ns:executionId></ns:GetReportRequest>")))
                .andExpect(soapFault());
    }
}
