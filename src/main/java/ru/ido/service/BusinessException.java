package ru.ido.service;

public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }

    static void require(boolean valid, String message) {
        if (!valid) throw new BusinessException(message);
    }
}
