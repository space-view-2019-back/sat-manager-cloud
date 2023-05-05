package com.ht.cloud.dto.ins;

import com.ht.cloud.enums.InstructionAddStatusEnum;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

@Data
public class OperateInsDTO {

    /**
     * 分组ID
     */
    @NotEmpty(message = "指令ID必填")
    private List<Long> insList;

//    @NotNull(message = "指令状态必填")
//    private InstructionAddStatusEnum status;

    @NotNull(message = "是否同意必填")
    private Boolean success;

    private Long loginId;
    private String loginIdStr;

    /**
     * 描述
     */
    private String description;

    public void setLoginId(Long loginId) {
        this.loginId = loginId;
        this.loginIdStr = loginId.toString();
    }
    private Integer beforeStatus;
}
