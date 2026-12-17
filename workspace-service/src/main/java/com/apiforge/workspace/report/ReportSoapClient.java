package com.apiforge.workspace.report;

import com.apiforge.workspace.soap.generated.GetReportRequest;
import com.apiforge.workspace.soap.generated.GetReportResponse;
import com.apiforge.workspace.soap.generated.Report;
import com.apiforge.workspace.soap.generated.ReportStatus;
import com.apiforge.workspace.soap.generated.SubmitReportRequest;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.SoapFaultClientException;

import javax.xml.datatype.XMLGregorianCalendar;
import javax.xml.namespace.QName;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Raw SOAP client for the Report Service (SubmitReport, GetReport).
 * Business faults are translated here; infrastructure errors become
 * ReportServiceUnavailableException so that Resilience4j can react to them.
 */
@Component
public class ReportSoapClient {

    private final WebServiceTemplate template;

    public ReportSoapClient(WebServiceTemplate reportWebServiceTemplate) {
        this.template = reportWebServiceTemplate;
    }

    public SubmitResult submit(ReportPayload p) {
        Report report = new Report();
        report.setExecutionId(p.executionId());
        report.setCampaignName(p.campaignName());
        report.setTotalRequests(p.totalRequests());
        report.setSuccessCount(p.successCount());
        report.setFailureCount(p.failureCount());
        report.setTotalDurationMs(p.totalDurationMs());
        report.setStatus(ReportStatus.fromValue(p.status()));

        SubmitReportRequest request = new SubmitReportRequest();
        request.setReport(report);
        try {
            template.marshalSendAndReceive(request);
            return SubmitResult.SUBMITTED;
        } catch (SoapFaultClientException e) {
            String code = faultCode(e);
            if ("DuplicateReport".equals(code)) {
                return SubmitResult.SUBMITTED; // already archived (e.g. response lost on a previous attempt)
            }
            if ("InvalidReportPayload".equals(code)) {
                throw new ReportRejectedException(e.getFaultStringOrReason());
            }
            throw new ReportServiceUnavailableException("SOAP fault from Report Service: " + code, e);
        } catch (RuntimeException e) {
            throw new ReportServiceUnavailableException("Report Service unreachable: " + e.getMessage(), e);
        }
    }

    /** Returns empty when the Report Service answers ExecutionNotFound. */
    public Optional<ReportPayload> getReport(String executionId) {
        GetReportRequest request = new GetReportRequest();
        request.setExecutionId(executionId);
        try {
            GetReportResponse response = (GetReportResponse) template.marshalSendAndReceive(request);
            Report r = response.getReport();
            return Optional.of(new ReportPayload(r.getExecutionId(), r.getCampaignName(), r.getTotalRequests(),
                    r.getSuccessCount(), r.getFailureCount(), r.getTotalDurationMs(), r.getStatus().value(),
                    toLocal(r.getArchivedAt())));
        } catch (SoapFaultClientException e) {
            String code = faultCode(e);
            if ("ExecutionNotFound".equals(code)) {
                return Optional.empty();
            }
            throw new ReportServiceUnavailableException("SOAP fault from Report Service: " + code, e);
        } catch (RuntimeException e) {
            throw new ReportServiceUnavailableException("Report Service unreachable: " + e.getMessage(), e);
        }
    }

    private static String faultCode(SoapFaultClientException e) {
        QName code = e.getSoapFault().getFaultCode();
        return code == null ? "" : code.getLocalPart();
    }

    private static LocalDateTime toLocal(XMLGregorianCalendar c) {
        return c == null ? null : c.toGregorianCalendar().toZonedDateTime().toLocalDateTime();
    }
}
