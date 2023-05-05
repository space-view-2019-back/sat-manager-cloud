package com.ht.cloud.bo.param;

import com.ht.cloud.enums.ReportConditionTypeEnum;
import com.ht.cloud.enums.ReportPermissionTypeEnum;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

@Data
public class ReportConditionBO implements Serializable {

    @NotNull(message = "查询条件必填")
    private SaveReportQueryBO queryInfo;

    /**
    * 专业组
    */
    @NotNull(message = "专业组必填")
    private Long roleGroup;

    /**
     * 条件名称
     */
    @NotBlank(message = "条件名称必填")
    private String conditionName;

    /**
     * 查询类型
     */
    @NotNull(message = "查询类型必填")
    private ReportConditionTypeEnum conditionType;


    /**
     * 权限类型
     */
    @NotNull(message = "权限类型必填")
    private ReportPermissionTypeEnum permissionType;

    /**
     * 权限信息
     */
    private String permissionInfo;

    /**
     * 卫星ID
     */
    @NotNull(message = "卫星ID必填")
    private Long satelliteId;

    private Long id;

}
