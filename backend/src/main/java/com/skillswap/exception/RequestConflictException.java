package com.skillswap.exception;

public class RequestConflictException extends RuntimeException {
    public RequestConflictException() { super("The email or username is already in use."); }
}

