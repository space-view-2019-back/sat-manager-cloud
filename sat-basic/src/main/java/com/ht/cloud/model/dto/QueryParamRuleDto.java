package com.ht.cloud.model.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.model.entity.BParamRule;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryParamRuleDto extends Page<BParamRule> {

    private static final long serialVersionUID = 1L;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String name;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String code;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Long satelliteId;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String ruleId;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String fakeId;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String associateRuleId;

    public QueryParamRuleDto(Long satelliteId, String ruleId, String fakeId) {
        super(1, 9999);
        this.satelliteId = satelliteId;
        this.ruleId = ruleId;
        this.fakeId = fakeId;
    }

    public QueryParamRuleDto(String name, String code, Long satelliteId, String ruleId, String fakeId) {
        super(1, 9999);
        this.name = name;
        this.code = code;
        this.satelliteId = satelliteId;
        this.ruleId = ruleId;
        this.fakeId = fakeId;
    }

    public QueryParamRuleDto(Long satelliteId, String associateRuleId) {
        super();
        this.satelliteId = satelliteId;
        this.associateRuleId = associateRuleId;
    }

}
