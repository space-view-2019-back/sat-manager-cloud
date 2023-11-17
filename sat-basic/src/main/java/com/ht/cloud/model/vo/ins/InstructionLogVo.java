package com.ht.cloud.model.vo.ins;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.model.dto.InstructionApplyInfoDTO;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.model.enums.InstructionApplyStatus;
import com.ht.cloud.model.enums.OperateTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;


@Data
@NoArgsConstructor
public class InstructionLogVo {

    private InstructionApplyStatus insStatus;


    private OperateTypeEnum operateType;

    /**
     * 之前值
     */
    private String beforeInsInfo;

    /**
     * 之后值
     */
    private String afterInsInfo;

    /**
     * 描述
     */
    private String description;


    private SUser userInfo;

    /**
     * 审核人
     */
    private List<InstructionApplyInfoDTO> applyInfo;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime createTime;

    public InstructionLogVo(InstructionApplyStatus insStatus, OperateTypeEnum operateType, String beforeInsInfo, String afterInsInfo, String description, LocalDateTime createTime) {
        this.insStatus = insStatus;
        this.operateType = operateType;
        this.beforeInsInfo = beforeInsInfo;
        this.afterInsInfo = afterInsInfo;
        this.description = description;
        this.createTime = createTime;
    }
}
