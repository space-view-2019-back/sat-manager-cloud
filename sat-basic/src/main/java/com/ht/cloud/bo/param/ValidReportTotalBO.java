package com.ht.cloud.bo.param;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

@Data
public class ValidReportTotalBO implements Serializable {

    @NotNull(message = "查询条件必填")
    private ReportQueryBO queryInfo;

    @NotNull(message = "ID必填")
    private Long id;

}
