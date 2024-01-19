package com.ht.cloud.model.dto.ins;

import com.ht.cloud.model.entity.BUserSequenceInstruction;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import com.taobao.api.internal.mapping.ApiField;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructionSeqDTO {

    @NotBlank(message = "指令类型不能为空")
    @ApiField("指令类型")
    private String insType;

    @ApiField("指令代号")
    private String insCode;

    @ApiField("星上代号")
    private String fileCode;

    @ApiField("指令名称")
    private String insName;

    @ApiField("指令内容")
    private String insContent;

    private Long insId;

    private Integer sort;

    public BUserSequenceInstruction transSeqIns() {
        BUserSequenceInstruction userSequenceInstruction = new BUserSequenceInstruction();
        userSequenceInstruction.setInstructionId(insId);
        userSequenceInstruction.setType(InstructionTypeEnum.getEnum(insType));
        userSequenceInstruction.setCode(insCode);
        userSequenceInstruction.setName(insName);
        userSequenceInstruction.setContent(insContent);
        return userSequenceInstruction;
    }


    public InstructionSeqDTO(String insType, String fileCode, String insCode, String insName, String insContent) {
        this.insType = insType;
        this.fileCode = fileCode;
        this.insCode = insCode;
        this.insName = insName;
        this.insContent = insContent;
    }
}
