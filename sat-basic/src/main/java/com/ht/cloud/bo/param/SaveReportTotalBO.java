package com.ht.cloud.bo.param;

import com.ht.cloud.enums.ReportPermissionTypeEnum;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaveReportTotalBO implements Serializable {


    @NotNull(message = "报表内容必填")
    private List<List<ReportTotalDetailBO>> totalDetailList;

    @NotNull(message = "报表ID必填")
    private Long id;

}
