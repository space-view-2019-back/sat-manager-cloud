package com.ht.cloud.dto.report;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ParamReportQueryDTO {

    @NotNull(message = "报表ID必填")
    private Long reportId;

    @NotBlank(message = "查询语句必填")
    private String sql;

}
