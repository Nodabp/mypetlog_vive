package com.mypetlog.mypetlogapi.search;

public class InvalidSearchSortException extends IllegalArgumentException {
    public InvalidSearchSortException() {
        super("Unsupported search sort field");
    }
}
