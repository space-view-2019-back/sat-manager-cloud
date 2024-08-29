package com.ht.cloud.model.dto;


import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class PushObsAisDto {

    private String path;

    private Integer sourceType = 1;

    public PushObsAisDto(String path) {
        this.path = path;
    }
}
