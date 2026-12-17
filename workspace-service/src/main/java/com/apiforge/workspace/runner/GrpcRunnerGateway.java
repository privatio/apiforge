package com.apiforge.workspace.runner;

import com.apiforge.runner.grpc.RunCollectionMessage;
import com.apiforge.runner.grpc.RunRequestMessage;
import com.apiforge.runner.grpc.RunResult;
import com.apiforge.runner.grpc.RunnerServiceGrpc;
import io.grpc.ManagedChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.concurrent.TimeUnit;

@Component
public class GrpcRunnerGateway implements RunnerGateway {

    private final ManagedChannel channel;
    private final long deadlineMs;

    public GrpcRunnerGateway(ManagedChannel runnerChannel,
                             @Value("${workspace.runner.deadline-ms}") long deadlineMs) {
        this.channel = runnerChannel;
        this.deadlineMs = deadlineMs;
    }

    /** A deadline is absolute, so a fresh stub (and deadline) is created for every call. */
    private RunnerServiceGrpc.RunnerServiceBlockingStub stub() {
        return RunnerServiceGrpc.newBlockingStub(channel).withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS);
    }

    @Override
    public RunResult runRequest(RunRequestMessage message) {
        return stub().runRequest(message);
    }

    @Override
    public Iterator<RunResult> runCollection(RunCollectionMessage message) {
        return stub().runCollection(message);
    }
}
