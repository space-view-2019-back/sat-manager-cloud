package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TemplateTypeEnum {

    DATA_TRANSMISSION_TEMPLATE(1, "数传指令模板"),
    IMAGING_TEMPLATE(2, "成像指令模板");

    private Integer type;

    private String description;

    public static TemplateTypeEnum getEnum(Integer insertType) {
        TemplateTypeEnum[] enums = TemplateTypeEnum.values();
        for (TemplateTypeEnum temp : enums) {
            if (temp.getType().equals(insertType)) {
                return temp;
            }
        }
        return null;
    }
}
