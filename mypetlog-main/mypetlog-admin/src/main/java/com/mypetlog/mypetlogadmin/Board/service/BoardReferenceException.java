package com.mypetlog.mypetlogadmin.Board.service;

public class BoardReferenceException extends RuntimeException {
    private final String field;
    public BoardReferenceException(String field, String message) { super(message); this.field = field; }
    public String field() { return field; }
}
