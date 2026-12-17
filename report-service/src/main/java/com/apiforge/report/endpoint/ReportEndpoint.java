package com.apiforge.report.endpoint;

import com.apiforge.report.config.WebServiceConfig;
import com.apiforge.report.domain.ReportEntity;
import com.apiforge.report.generated.GetReportRequest;
import com.apiforge.report.generated.GetReportResponse;
import com.apiforge.report.generated.ListReportsRequest;
import com.apiforge.report.generated.ListReportsResponse;
import com.apiforge.report.generated.Report;
import com.apiforge.report.generated.ReportStatus;
import com.apiforge.report.generated.SubmitReportRequest;
import com.apiforge.report.generated.SubmitReportResponse;
import com.apiforge.report.service.ReportArchiveService;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import java.time.ZoneId;
import java.util.GregorianCalendar;

@Endpoint
public class ReportEndpoint {

    private static final String NS = WebServiceConfig.NAMESPACE;

    private final ReportArchiveService service;

    public ReportEndpoint(ReportArchiveService service) {
        this.service = service;
    }

    @PayloadRoot(namespace = NS, localPart = "SubmitReportRequest")
    @ResponsePayload
    public SubmitReportResponse submitReport(@RequestPayload SubmitReportRequest request) {
        ReportEntity saved = service.submit(request.getReport());
        SubmitReportResponse response = new SubmitReportResponse();
        response.setExecutionId(saved.getExecutionId());
        response.setArchived(true);
        return response;
    }

    @PayloadRoot(namespace = NS, localPart = "GetReportRequest")
    @ResponsePayload
    public GetReportResponse getReport(@RequestPayload GetReportRequest request) {
        GetReportResponse response = new GetReportResponse();
        response.setReport(toXml(service.get(request.getExecutionId())));
        return response;
    }

    @PayloadRoot(namespace = NS, localPart = "ListReportsRequest")
    @ResponsePayload
    public ListReportsResponse listReports(@RequestPayload ListReportsRequest request) {
        ListReportsResponse response = new ListReportsResponse();
        service.list().forEach(e -> response.getReport().add(toXml(e)));
        return response;
    }

    private Report toXml(ReportEntity e) {
        Report r = new Report();
        r.setExecutionId(e.getExecutionId());
        r.setCampaignName(e.getCampaignName());
        r.setTotalRequests(e.getTotalRequests());
        r.setSuccessCount(e.getSuccessCount());
        r.setFailureCount(e.getFailureCount());
        r.setTotalDurationMs(e.getTotalDurationMs());
        r.setStatus(ReportStatus.fromValue(e.getStatus()));
        r.setArchivedAt(toXmlDate(e.getArchivedAt()));
        return r;
    }

    private XMLGregorianCalendar toXmlDate(java.time.LocalDateTime dt) {
        try {
            return DatatypeFactory.newInstance()
                    .newXMLGregorianCalendar(GregorianCalendar.from(dt.atZone(ZoneId.systemDefault())));
        } catch (DatatypeConfigurationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
