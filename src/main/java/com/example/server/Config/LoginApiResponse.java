package com.example.server.Config;


import lombok.Builder;
import lombok.Data;

/**
 * Standard API response for reactive login and other endpoints.
 */
@Data
@Builder
public class LoginApiResponse {

    /** 1 = success, 0 = failure */
    private int success;

    /** HTTP status code or custom code */
    private int code;

    /** Payload for response, e.g., tokens, user info */
    private Object data;

    /** Message for client */
    private String message;

    /** Optional metadata (can include endpoint info, pagination, etc.) */
    private Object meta;
}

