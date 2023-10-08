package com.ht.cloud.model.dto.ins;

import com.ht.cloud.model.dto.InstructionApplyInfoDTO;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportInsExcelDTO {

    /**
     * 分组
     */
    @NotBlank(message = "指令分组不能为空")
//    @Pattern(regexp = "^[A-Z]{1,3}[-][\\s\\S]{2,6}$", message = "指令分组格式错误。EG:AB-测试")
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

    private Long verifyId;

    private List<InstructionApplyInfoDTO> applyInfoList = new ArrayList<>();


    public ImportInsExcelDTO(String group, String fileCode, String insCode, String insName, String insType, String insContent, String verifyInfo, String applyInfo) {
        this.group = group;
        this.fileCode = fileCode;
        this.insCode = insCode;
        this.insName = insName;
        this.insType = insType;
        this.insContent = insContent;
        this.verifyInfo = verifyInfo;
        this.applyInfo = applyInfo;
    }
}
