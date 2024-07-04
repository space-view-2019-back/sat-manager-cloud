package com.ht.cloud.model.vo.ef;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.model.entity.BInstructionTemplate;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class EfInsTempVo {


    /**
     * 指令模板ID
     */
    @NotNull
    private Long templateId;

    /**
     * 模板名称
     */
    private String templateName;

    /**
     * 1-指令块
     * 2-数据块
     */
    @JsonIgnore
    private Integer type;

    /**
     * 模板详情
     */
    private List<EfBlockCategoryVo> templateDetailList;


    public EfInsTempVo(Long templateId, String templateName, Integer type) {
        this.templateId = templateId;
        this.templateName = templateName;
        this.type = type;
        this.templateDetailList = new ArrayList<>();
    }

    public static EfInsTempVo makeVo(BInstructionTemplate instructionTemplate) {
        return new EfInsTempVo(instructionTemplate.getId(), instructionTemplate.getName(), instructionTemplate.getType());
    }

    public static boolean isInsBlock(Integer type) {
        return type == 1;
    }

}