package com.ht.cloud.dto.rule;

import com.ht.cloud.vo.rule.ErrorInfoVo;
import com.ht.cloud.vo.rule.RuleCaclExpVo;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaveJudeRuleConfigDTO {

	private Long id;

	/**
	 * 判读类型
	 11 直接指令公共前判
	 12 直接指令公共后判
	 21 间接指令公共前判
	 22 间接指令公共后判
	 31 程控数据块公共前判
	 32 程控数据块公共后判
	 41 程控指令块公共前判
	 42 程控指令块公共后判
	 51 指令私有前判
	 52 指令私有后判
	 61 故障指令私有前判
	 62 故障指令私有后判
	 71 故障指令组私有前判
	 72 故障指令组私有后判
	 101 遥测参数判读规则
	 102 自定义参数判读规则
	 201 故障判读规则
	 */
	@NotNull(message = "判读类型必填")
	private Integer type;

	/**
	 * 判读关联数据id，如指令id、遥测参数id、自定义参数id、故障id
	 */
	private Long typeId;

	/**
	 * 判读通过执行措施
	 */
	private Object successHandleConfig;

	/**
	 * 判读失败执行措施
	 */
	@NotNull(message = "判读失败执行措施必填")
	private Object failHandleConfig;

	/**
	 * 卫星id
	 */
	@NotNull(message = "卫星id必填")
	private Long satelliteId;

	/**
	 * 判断表达式必填
	 */
	@NotNull(message = "判断表达式必填")
	private RuleCaclExpVo formulaInfo;

	private ErrorInfoVo errorInfo;

	private String ruleDesc;
}
