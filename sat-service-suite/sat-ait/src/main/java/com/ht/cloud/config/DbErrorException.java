package com.ht.cloud.config;

public class DbErrorException extends RuntimeException{

    public DbErrorException(String message) {
        super(message);
    }

}
