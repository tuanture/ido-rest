package ru.ido.service;

public class RecordNotFoundException extends BusinessException {
    public RecordNotFoundException() {
        super("Запись не найдена.");
    }
}
