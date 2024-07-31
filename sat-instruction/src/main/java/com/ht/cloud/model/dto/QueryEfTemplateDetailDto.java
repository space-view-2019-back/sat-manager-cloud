package com.ht.cloud.model.dto;

import com.ht.cloud.model.enums.InsTempType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class QueryEfTemplateDetailDto {

    @NotBlank
    @Pattern(regexp = "[0-9A-F]{4,6}")
    private String satelliteIdentify;

    private List<Long> templateIdList;

    private InsTempType type;

    public QueryEfTemplateDetailDto(List<Long> templateIdList) {
        this.templateIdList = templateIdList;
    }
}