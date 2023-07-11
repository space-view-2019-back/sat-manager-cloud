package com.ht.cloud.exception;

import lombok.Data;

@Data
public class FrameException extends RuntimeException{

    public FrameException(String message){
        super(message);
    }
}
