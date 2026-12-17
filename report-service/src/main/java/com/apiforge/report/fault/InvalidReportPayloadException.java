package com.apiforge.report.fault;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

@SoapFault(faultCode = FaultCode.CUSTOM,
        customFaultCode = "{http://apiforge.com/report}InvalidReportPayload")
public class InvalidReportPayloadException extends RuntimeException {
    public InvalidReportPayloadException(String message) {
        super(message);
    }
}
