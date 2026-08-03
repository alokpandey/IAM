package com.iam.exception;

/**
 * qcell
 * exception thrown when synchronization with azure ad fails
 */
public class SyncException extends RuntimeException {

    public SyncException(String message) {
        super(message);
    }

    public SyncException(String message, Throwable cause) {
        super(message, cause);
    }
}

