package com.apiforge.report.fault;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

@SoapFault(faultCode = FaultCode.CUSTOM,
        customFaultCode = "{http://apiforge.com/report}ExecutionNotFound")
public class ExecutionNotFoundException extends RuntimeException {
    public ExecutionNotFoundException(String executionId) {
        super("No report found for execution " + executionId);
    }
}
