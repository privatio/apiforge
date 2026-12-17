package com.apiforge.workspace.runner;

import com.apiforge.runner.grpc.RunCollectionMessage;
import com.apiforge.runner.grpc.RunRequestMessage;
import com.apiforge.runner.grpc.RunResult;

import java.util.Iterator;

/** Port to the Runner Service (implemented with gRPC; mocked in tests). */
public interface RunnerGateway {

    /** Unary RPC. */
    RunResult runRequest(RunRequestMessage message);

    /** Server-streaming RPC: results arrive while the iterator is consumed. */
    Iterator<RunResult> runCollection(RunCollectionMessage message);
}
