package com.apiforge.runner.security;

public class BlockedDestinationException extends Exception {
    public BlockedDestinationException(String message) {
        super(message);
    }
}
