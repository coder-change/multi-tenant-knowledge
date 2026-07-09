package com.example.knowledge.exception;

/**
 * 配额超限异常
 */
public class QuotaExceededException extends BusinessException {

    public QuotaExceededException(String message) {
        super(message);
    }
}
