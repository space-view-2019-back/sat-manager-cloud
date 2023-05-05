package com.ht.cloud.dto.ins;

import com.ht.cloud.dto.InstructionApplyInfoDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportInsExcelTemplateDTO {

    /**
     * 分组
     */
    @NotBlank(message = "指令分组不能为空")
    private String group;

    /**
     * 代号
     */
    @NotBlank(message = "指令代号不能为空")
    private String fileCode;

    /**
     * 代号
     */
    @NotBlank(message = "指令代号不能为空")
    private String insCode;

    /**
     * 名称
     */
    @NotBlank(message = "指令名称不能为空")
    private String insName;


    /**
    * 指令类型
    */
    @NotBlank(message = "指令类型不能为空")
    private String insType;

    /**
     * 指令内容
     */
    @NotBlank(message = "指令内容不能为空")
    private String insContent;

    @NotBlank(message = "校对人不能为空")
    private String verifyInfo;

    @NotBlank(message = "审核人不能为空")
    private String applyInfo;

}
