package com.ht.cloud.enums;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import scala.Int;

@Getter
@AllArgsConstructor
public enum ReportCycleTypeEnum {

	/**
	 * 轨道
	 */
	ORBIT(1,0, DatePattern.NORM_DATETIME_MINUTE_PATTERN,"轨道周期(%s分)"),
	/**
	 * 天
	 */
	DAY(2,1,DatePattern.NORM_DATE_PATTERN,"天"),

	/**
	 * 月
	 */
	MONTH(3,1,DatePattern.NORM_MONTH_PATTERN,"月");

	@JsonValue
	@EnumValue
	private Integer type;

	private Integer defVal;

	private String timeFmt;

	private String desc;

	@JsonCreator
	public static ReportCycleTypeEnum getEnum(Integer type) {
		ReportCycleTypeEnum[] enums = ReportCycleTypeEnum.values();
		for (ReportCycleTypeEnum temp : enums) {
			if (temp.getType().equals(type)) {
				return temp;
			}
		}
		return null;
	}

}
