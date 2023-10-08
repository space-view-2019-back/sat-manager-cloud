package com.ht.cloud.model.dto.permission;

import com.ht.cloud.model.enums.PermissionApplyStatusEnum;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ApplyPermissionDTO {

    /**
     * 申请ID
     */
    @NotNull(message = "申请ID不能为空")
    private Long applyId;


    /**
     * 描述
     */
    @NotEmpty(message = "描述不能为空")
    private String description;

    /**
     * 审批状态
     */
    @NotNull(message = "审批状态{1 部分同意,2 同意,3拒绝}")
    private PermissionApplyStatusEnum status;

    /**
     * 同意列表
     */
    private List<String> applyList;

    /**
     * 拒绝列表
     */
    private List<String> rejectList;

}
