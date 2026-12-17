package com.apiforge.report.fault;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

@SoapFault(faultCode = FaultCode.CUSTOM,
        customFaultCode = "{http://apiforge.com/report}DuplicateReport")
public class DuplicateReportException extends RuntimeException {
    public DuplicateReportException(String executionId) {
        super("A report is already archived for execution " + executionId);
    }
}
