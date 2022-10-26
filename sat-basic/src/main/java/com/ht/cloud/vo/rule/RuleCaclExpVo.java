package com.ht.cloud.vo.rule;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RuleCaclExpVo {
	
	private Long fakeId;

	@NotEmpty(message = "表达式类型必填")
	private String type;

	private RuleParamVo form;

	private String logic;

	@JsonProperty("isLast")
	private boolean isLast;
	
	@Builder.Default
	private List<RuleCaclExpVo> children = new ArrayList<>();
	
}
