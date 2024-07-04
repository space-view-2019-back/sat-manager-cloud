package com.ht.cloud.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QueryEfTemplateDetailDto {

    @NotBlank
    @Pattern(regexp = "[0-9A-F]{4,6}")
    private String satelliteIdentify;

    private Long templateId;

    public QueryEfTemplateDetailDto(Long templateId) {
        this.templateId = templateId;
    }
}