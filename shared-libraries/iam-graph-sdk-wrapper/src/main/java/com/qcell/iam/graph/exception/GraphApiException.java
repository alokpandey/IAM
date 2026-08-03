/**
 * qcell
 * base exception for microsoft graph api operations
 */
package com.qcell.iam.graph.exception;

/**
 * base exception for all graph api related errors.
 * wraps underlying graph sdk exceptions with additional context.
 * 
 * @since 1.0.0
 */
public class GraphApiException extends RuntimeException {

    private final String errorCode;
    private final Integer statusCode;

    /**
     * creates graph api exception with message.
     * 
     * @param message error message
     */
    public GraphApiException(String message) {
        super(message);
        this.errorCode = "GRAPH_API_ERROR";
        this.statusCode = null;
    }

    /**
     * creates graph api exception with message and cause.
     * 
     * @param message error message
     * @param cause underlying exception
     */
    public GraphApiException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "GRAPH_API_ERROR";
        this.statusCode = null;
    }

    /**
     * creates graph api exception with full details.
     * 
     * @param message error message
     * @param errorCode specific error code
     * @param statusCode http status code
     * @param cause underlying exception
     */
    public GraphApiException(String message, String errorCode, Integer statusCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.statusCode = statusCode;
    }

    /**
     * gets the error code.
     * 
     * @return error code
     */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * gets the http status code.
     * 
     * @return status code or null if not available
     */
    public Integer getStatusCode() {
        return statusCode;
    }
}

