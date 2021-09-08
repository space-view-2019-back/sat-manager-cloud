package com.ht.cloud.bo;

import lombok.Data;

@Data
public class ParamRuleMessageBO {
    private String paramName;
    private String content;
    private String type;
    private String previousRuleDesc;
    private String currentRuleDesc;

}
