package com.lnct.pharmacy.exception;

/** Rule violation (HTTP 400). */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) { super(message); }
}
