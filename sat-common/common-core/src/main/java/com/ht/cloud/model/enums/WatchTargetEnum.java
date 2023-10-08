package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum WatchTargetEnum {

	DIRECT_INS_COM(1,"直接指令公共前/后判"),
	INDIRECT_INS_COM(2,"间接指令公共前/后判"),
	PROGRAM_DATA_BLOCK_COM(3,"程控数据块公共前/后判"),
	PROGRAM_INS_BLOCK_COM(4,"程控指令块公共前/后判"),
	DIRECT_INS_PRI(5,"指令私有前/后判"),
	ERROR_INS_PRI(6,"故障指令私有前/后判"),
	ERROR_INS_GROUP_PRI(7,"故障指令组私有前/后判"),
	TELEMETRY_PARAM(10,"遥测参数判读规则"),
	CUSTOM_PARAM(11,"自定义参数判读规则"),
	ERROR_RULE(20,"故障判读规则");


	@JsonValue
	@EnumValue
	private Integer type;

	private String desc;

	@JsonCreator
	public static WatchTargetEnum getEnum(Integer type) {
		WatchTargetEnum[] enums = WatchTargetEnum.values();
		for (WatchTargetEnum temp : enums) {
			if (temp.getType().equals(type)) {
				return temp;
			}
		}
		return null;
	}
	
}
